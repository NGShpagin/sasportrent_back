package ru.saschoolsport.user.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.saschoolsport.contracts.cart.CreateCart;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

@FeignClient(name = "cart-service", configuration = InternalApiKeyFeignConfig.class)
public interface CartServiceClient {

    @PostMapping("/v1/internal/cart")
    void createUserCart(@RequestBody CreateCart.Request request);
}
