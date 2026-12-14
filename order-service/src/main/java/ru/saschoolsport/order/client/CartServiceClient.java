package ru.saschoolsport.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import ru.saschoolsport.contracts.cart.GetCart;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "cart-service", configuration = InternalApiKeyFeignConfig.class)
public interface CartServiceClient {

    @GetMapping("/v1/internal/cart")
    GetCart.Response internalGetUserCart(@RequestHeader("X-User-Id") UUID userId);

    @DeleteMapping("/v1/internal/cart")
    void clearCart(@RequestHeader("X-User-Id") UUID userId);
}
