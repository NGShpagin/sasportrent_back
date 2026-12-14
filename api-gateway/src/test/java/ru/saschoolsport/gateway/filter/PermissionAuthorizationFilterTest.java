package ru.saschoolsport.gateway.filter;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import ru.saschoolsport.gateway.client.AuthorizationServiceUnavailableException;
import ru.saschoolsport.gateway.client.UserPermissionsClient;
import ru.saschoolsport.gateway.config.GatewayAuthorizationProperties;
import ru.saschoolsport.gateway.config.SecurityConfig;
import ru.saschoolsport.gateway.filter.PermissionAuthorizationFilter.AuthorizationMatch.Kind;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Uses the real gateway.authorization.rules from application.yml, so config regressions are caught. */
@ExtendWith(MockitoExtension.class)
class PermissionAuthorizationFilterTest {

    static GatewayAuthorizationProperties properties;

    @Mock UserPermissionsClient permissionsClient;
    @Mock WebFilterChain chain;
    PermissionAuthorizationFilter filter;

    @BeforeAll
    static void loadRealRules() throws Exception {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));
        properties = new Binder(ConfigurationPropertySources.from(sources))
                .bind("gateway.authorization", GatewayAuthorizationProperties.class)
                .orElseThrow(() -> new AssertionError("gateway.authorization missing from application.yml"));
    }

    @BeforeEach
    void setUp() {
        filter = new PermissionAuthorizationFilter(
                SecurityConfig.PUBLIC_EXACT_PATHS, SecurityConfig.PUBLIC_PREFIX_PATHS, properties, permissionsClient);
    }

    private void assertRule(HttpMethod method, String path, Kind kind, String permission) {
        PermissionAuthorizationFilter.AuthorizationMatch match = filter.match(method, path);
        assertThat(match.kind()).as("%s %s", method, path).isEqualTo(kind);
        assertThat(match.permission()).as("%s %s permission", method, path).isEqualTo(permission);
    }

    // ---- rule table ----

    @Test
    void userEndpointsMapToUserPermissions() {
        assertRule(HttpMethod.GET, "/api/v1/users", Kind.REQUIRE, "user-service.users.read");
        assertRule(HttpMethod.GET, "/api/v1/users/123", Kind.REQUIRE, "user-service.users.read");
        assertRule(HttpMethod.POST, "/api/v1/users", Kind.REQUIRE, "user-service.users.create");
        assertRule(HttpMethod.PUT, "/api/v1/users/123", Kind.REQUIRE, "user-service.users.update");
        assertRule(HttpMethod.DELETE, "/api/v1/users/123", Kind.REQUIRE, "user-service.users.delete");
        assertRule(HttpMethod.GET, "/api/users", Kind.DENY, null);
    }

    @Test
    void roleAndPermissionManagementRequiresRolesManage_includingNewEndpoints() {
        assertRule(HttpMethod.GET, "/api/v1/roles", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.POST, "/api/v1/roles", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.POST, "/api/v1/roles/5/permissions", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.PUT, "/api/v1/roles/7/users/abc", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.DELETE, "/api/v1/roles/7/users/abc", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.GET, "/api/v1/permissions", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.POST, "/api/v1/permissions", Kind.REQUIRE, "authz-service.roles.manage");
        assertRule(HttpMethod.GET, "/api/roles", Kind.DENY, null);
    }

    @Test
    void catalogCategoryListRequiresCatalogCategoriesRead() {
        assertRule(HttpMethod.GET, "/api/v1/categories", Kind.REQUIRE, "catalog-service.categories.read");
        assertRule(HttpMethod.HEAD, "/api/v1/categories", Kind.REQUIRE, "catalog-service.categories.read");
        assertRule(HttpMethod.POST, "/api/v1/categories", Kind.DENY, null);
        assertRule(HttpMethod.GET, "/api/v1/categories/1", Kind.DENY, null);
        assertRule(HttpMethod.GET, "/api/categories", Kind.DENY, null);
    }

    @Test
    void catalogPickupPointListRequiresPickupPointsRead() {
        assertRule(HttpMethod.GET, "/api/v1/pickup-points", Kind.REQUIRE, "catalog-service.pickup-points.read");
        assertRule(HttpMethod.HEAD, "/api/v1/pickup-points", Kind.REQUIRE, "catalog-service.pickup-points.read");
        assertRule(HttpMethod.POST, "/api/v1/pickup-points", Kind.DENY, null);
        assertRule(HttpMethod.GET, "/api/v1/pickup-points/1", Kind.DENY, null);
        assertRule(HttpMethod.GET, "/api/pickup-points", Kind.DENY, null);
    }

    @Test
    void catalogModelListRequiresCatalogModelsRead() {
        assertRule(HttpMethod.GET, "/api/v1/models", Kind.REQUIRE, "catalog-service.models.read");
        assertRule(HttpMethod.HEAD, "/api/v1/models", Kind.REQUIRE, "catalog-service.models.read");
        assertRule(HttpMethod.POST, "/api/v1/models/check-availability", Kind.REQUIRE, "catalog-service.models.check-availability");
        assertRule(HttpMethod.POST, "/api/v1/models/photos", Kind.REQUIRE, "catalog-service.models.create");
        assertRule(HttpMethod.POST, "/api/v1/models", Kind.REQUIRE, "catalog-service.models.create");
        assertRule(HttpMethod.PUT, "/api/v1/models/1", Kind.REQUIRE, "catalog-service.models.update");
        assertRule(HttpMethod.DELETE, "/api/v1/models/1", Kind.REQUIRE, "catalog-service.models.delete");
        assertRule(HttpMethod.GET, "/api/v1/models/1", Kind.REQUIRE, "catalog-service.models.read");
        assertRule(HttpMethod.GET, "/api/models", Kind.DENY, null);
    }

    @Test
    void currentUserEndpointsOnlyNeedAuthentication() {
        assertRule(HttpMethod.GET, "/api/v1/me/profile", Kind.SKIP, null);
        assertRule(HttpMethod.PUT, "/api/v1/me/profile", Kind.SKIP, null);
        assertRule(HttpMethod.GET, "/api/v1/me/permissions", Kind.SKIP, null);
        assertRule(HttpMethod.GET, "/api/me/profile", Kind.DENY, null);
        assertRule(HttpMethod.GET, "/api/v1/me/balance/history", Kind.SKIP, null);
        assertRule(HttpMethod.GET, "/api/v1/me/orders", Kind.SKIP, null);
        assertRule(HttpMethod.HEAD, "/api/v1/me/orders", Kind.SKIP, null);
        assertRule(HttpMethod.POST, "/api/v1/me/orders", Kind.DENY, null);
    }

    @Test
    void cartRequiresOwnCartPermissions() {
        assertRule(HttpMethod.GET, "/api/v1/cart", Kind.REQUIRE, "cart-service.cart.read");
        assertRule(HttpMethod.HEAD, "/api/v1/cart", Kind.REQUIRE, "cart-service.cart.read");
        assertRule(HttpMethod.PUT, "/api/v1/cart", Kind.REQUIRE, "cart-service.cart.update");
        assertRule(HttpMethod.POST, "/api/v1/cart", Kind.DENY, null);
        assertRule(HttpMethod.POST, "/api/v1/cart-items", Kind.REQUIRE, "cart-service.cart-items.create");
        assertRule(HttpMethod.PATCH, "/api/v1/cart-items/1", Kind.REQUIRE, "cart-service.cart-items.update");
        assertRule(HttpMethod.DELETE, "/api/v1/cart-items/1", Kind.REQUIRE, "cart-service.cart-items.delete");
        assertRule(HttpMethod.GET, "/api/v1/cart-items", Kind.DENY, null);
        assertRule(HttpMethod.DELETE, "/api/v1/cart-items", Kind.DENY, null);
        assertRule(HttpMethod.GET, "/api/cart", Kind.DENY, null);
    }

    @Test
    void allOrdersListRequiresOrdersRead() {
        assertRule(HttpMethod.GET, "/api/v1/orders", Kind.REQUIRE, "order-service.orders.read");
        assertRule(HttpMethod.HEAD, "/api/v1/orders", Kind.REQUIRE, "order-service.orders.read");
        assertRule(HttpMethod.POST, "/api/v1/orders", Kind.REQUIRE, "order-service.orders.create");
        assertRule(HttpMethod.POST, "/api/v1/orders/1/cancel", Kind.REQUIRE, "order-service.orders.cancel");
        assertRule(HttpMethod.POST, "/api/v1/orders/1/issue", Kind.REQUIRE, "order-service.orders.issue");
        assertRule(HttpMethod.POST, "/api/v1/orders/1/return", Kind.REQUIRE, "order-service.orders.return");
        assertRule(HttpMethod.GET, "/api/v1/orders/1", Kind.REQUIRE, "order-service.orders.read-own");
        assertRule(HttpMethod.HEAD, "/api/v1/orders/1", Kind.REQUIRE, "order-service.orders.read-own");
        assertRule(HttpMethod.POST, "/api/orders", Kind.DENY, null);
    }

    @Test
    void promocodesRequirePromocodesRead() {
        assertRule(HttpMethod.GET, "/api/v1/promocodes", Kind.REQUIRE, "promocode-service.promocodes.read");
        assertRule(HttpMethod.HEAD, "/api/v1/promocodes", Kind.REQUIRE, "promocode-service.promocodes.read");
        assertRule(HttpMethod.GET, "/api/v1/promocodes/1", Kind.REQUIRE, "promocode-service.promocodes.read");
        assertRule(HttpMethod.POST, "/api/v1/promocodes/check", Kind.SKIP, null);
        assertRule(HttpMethod.POST, "/api/v1/promocodes", Kind.REQUIRE, "promocode-service.promocodes.create");
        assertRule(HttpMethod.GET, "/api/promocodes", Kind.DENY, null);
    }

    @Test
    void everythingNotExplicitlyAllowedIsDenied() {
        assertRule(HttpMethod.GET, "/api/unknown", Kind.DENY, null);
        assertRule(HttpMethod.PATCH, "/api/v1/users/1", Kind.DENY, null);
        assertRule(HttpMethod.POST, "/api/v1/me/profile", Kind.DENY, null);
        assertRule(HttpMethod.DELETE, "/api/v1/permissions/1", Kind.REQUIRE, "authz-service.roles.manage");
    }

    // ---- filter behaviour ----

    private ServerWebExchange exchange(HttpMethod method, String path, String userId) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.method(method, path);
        if (userId != null) {
            request.header("X-User-Id", userId);
        }
        return MockServerWebExchange.from(request.build());
    }

    @Test
    void grantedPermissionPassesThrough() {
        when(permissionsClient.getPermissions("u1")).thenReturn(Mono.just(Set.of("user-service.users.read")));
        when(chain.filter(any())).thenReturn(Mono.empty());
        ServerWebExchange exchange = exchange(HttpMethod.GET, "/api/v1/users", "u1");

        filter.filter(exchange, chain).block();

        verify(chain).filter(exchange);
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void missingPermissionIs403() {
        when(permissionsClient.getPermissions("u1")).thenReturn(Mono.just(Set.of("user-service.users.read")));
        ServerWebExchange exchange = exchange(HttpMethod.DELETE, "/api/v1/users/9", "u1");

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    void missingUserIdHeaderIs401() {
        ServerWebExchange exchange = exchange(HttpMethod.GET, "/api/v1/users", null);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(permissionsClient);
        verify(chain, never()).filter(any());
    }

    @Test
    void authzServiceDownIs503NotAnImplicitAllow() {
        when(permissionsClient.getPermissions("u1"))
                .thenReturn(Mono.error(new AuthorizationServiceUnavailableException(new RuntimeException("boom"))));
        ServerWebExchange exchange = exchange(HttpMethod.GET, "/api/v1/users", "u1");

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verify(chain, never()).filter(any());
    }

    @Test
    void unknownApiPathIs403EvenForAuthenticatedUsers() {
        ServerWebExchange exchange = exchange(HttpMethod.GET, "/api/unknown", "u1");

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    void publicAndNonApiPathsSkipTheCheck() {
        when(chain.filter(any())).thenReturn(Mono.empty());

        filter.filter(exchange(HttpMethod.POST, "/api/v1/auth/login", null), chain).block();
        filter.filter(exchange(HttpMethod.GET, "/something-else", null), chain).block();

        verifyNoInteractions(permissionsClient);
    }
}
