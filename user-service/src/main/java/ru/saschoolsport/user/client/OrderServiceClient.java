package ru.saschoolsport.user.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.saschoolsport.contracts.order.GetOrderNumbers;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

@FeignClient(name = "order-service", configuration = InternalApiKeyFeignConfig.class)
public interface OrderServiceClient {

    @PostMapping("/v1/internal/orders/numbers")
    GetOrderNumbers.Response getOrderNumbers(@RequestBody GetOrderNumbers.Request request);
}
