package ru.saschoolsport.gateway.openapi;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import ru.saschoolsport.gateway.config.SecurityConfig;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Slf4j
@Service
public class OpenApiAggregationService {

    private final WebClient openApiWebClient;
    private final OpenApiProperties properties;
    private final OpenApiAggregator aggregator;
    private final JsonMapper jsonMapper;
    private final Set<String> publicPaths;
    private final ConcurrentHashMap<String, JsonNode> lastGood = new ConcurrentHashMap<>();
    private final AtomicReference<Cached> cache = new AtomicReference<>();
    private Mono<JsonNode> inFlight;

    public OpenApiAggregationService(
            @Qualifier("openApiWebClient") WebClient openApiWebClient,
            OpenApiProperties properties,
            OpenApiAggregator aggregator,
            JsonMapper jsonMapper
    ) {
        this.openApiWebClient = openApiWebClient;
        this.properties = properties;
        this.aggregator = aggregator;
        this.jsonMapper = jsonMapper;
        this.publicPaths = Arrays.stream(SecurityConfig.PUBLIC_EXACT_PATHS)
                .filter(path -> path.startsWith("/api/"))
                .collect(Collectors.toUnmodifiableSet());
    }

    public Mono<JsonNode> spec() {
        Cached cached = cache.get();
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return Mono.just(cached.document());
        }
        return reload();
    }

    private synchronized Mono<JsonNode> reload() {
        Cached cached = cache.get();
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return Mono.just(cached.document());
        }
        if (inFlight != null) {
            return inFlight;
        }
        Mono<JsonNode> load = fetchAll()
                .doOnNext(document -> cache.set(new Cached(document, Instant.now().plus(properties.getCacheTtl()))))
                .doFinally(signal -> {
                    synchronized (OpenApiAggregationService.this) {
                        inFlight = null;
                    }
                })
                .cache();
        inFlight = load;
        return load;
    }

    private Mono<JsonNode> fetchAll() {
        List<OpenApiProperties.Service> services = properties.getServices();
        if (services == null || services.isEmpty()) {
            return Mono.error(new OpenApiUnavailableException());
        }
        return Flux.fromIterable(services)
                .flatMap(this::fetch)
                .collectMap(spec -> spec.name())
                .flatMap(byName -> {
                    List<OpenApiAggregator.ServiceSpec> ordered = inConfiguredOrder(services, byName);
                    if (ordered.isEmpty()) {
                        return Mono.error(new OpenApiUnavailableException());
                    }
                    return Mono.fromCallable(() -> aggregator.merge(properties.getTitle(), ordered, publicPaths));
                });
    }

    private Mono<OpenApiAggregator.ServiceSpec> fetch(OpenApiProperties.Service service) {
        return openApiWebClient.get()
                .uri("http://{service}/v3/api-docs", service.getName())
                .retrieve()
                .bodyToMono(String.class)
                .timeout(properties.getFetchTimeout())
                .map(body -> {
                    JsonNode document = jsonMapper.readTree(body);
                    lastGood.put(service.getName(), document);
                    return new OpenApiAggregator.ServiceSpec(service.getName(), service.getPaths(), document);
                })
                .onErrorResume(ex -> {
                    JsonNode previous = lastGood.get(service.getName());
                    if (previous != null) {
                        log.warn("OpenAPI fetch failed for {}, using the previous document: {}",
                                service.getName(), ex.toString());
                        return Mono.just(new OpenApiAggregator.ServiceSpec(service.getName(), service.getPaths(), previous));
                    }
                    log.warn("OpenAPI fetch failed for {}: {}", service.getName(), ex.toString());
                    return Mono.empty();
                });
    }

    private static List<OpenApiAggregator.ServiceSpec> inConfiguredOrder(
            List<OpenApiProperties.Service> services,
            Map<String, OpenApiAggregator.ServiceSpec> byName
    ) {
        List<OpenApiAggregator.ServiceSpec> ordered = new ArrayList<>();
        for (OpenApiProperties.Service service : services) {
            OpenApiAggregator.ServiceSpec spec = byName.get(service.getName());
            if (spec != null) {
                ordered.add(spec);
            }
        }
        return ordered;
    }

    private record Cached(JsonNode document, Instant expiresAt) {
    }
}
