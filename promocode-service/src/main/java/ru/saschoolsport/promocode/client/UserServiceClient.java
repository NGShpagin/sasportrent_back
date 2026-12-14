package ru.saschoolsport.promocode.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "user-service", configuration = InternalApiKeyFeignConfig.class)
public interface UserServiceClient {

    @GetMapping("/v1/internal/users/{id}/check")
    boolean checkUserExist(@PathVariable("id") UUID userId);
}
