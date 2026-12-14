package ru.saschoolsport.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.saschoolsport.contracts.catalog.CheckModelAvailability;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;
import ru.saschoolsport.contracts.catalog.GetPickupPoint;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "catalog-service", configuration = InternalApiKeyFeignConfig.class)
public interface CatalogServiceClient {

    @PostMapping("/v1/internal/models/info")
    GetModelsInfo.Response getModelsInfo(@RequestBody GetModelsInfo.Request request);

    @GetMapping("/v1/internal/pickup-points/{id}")
    GetPickupPoint.Response getPickupPointById(@PathVariable("id") UUID id);

    @PostMapping("/v1/models/check-availability")
    CheckModelAvailability.Response checkModelAvailability(@RequestBody CheckModelAvailability.Request request);
}
