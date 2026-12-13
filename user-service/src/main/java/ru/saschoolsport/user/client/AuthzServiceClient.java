package ru.saschoolsport.user.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import ru.saschoolsport.user.config.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "authz-service", configuration = InternalApiKeyFeignConfig.class)
public interface AuthzServiceClient {

    @PutMapping("/v1/internal/roles/{code}/users/{userId}")
    void assignRoleByCode(@PathVariable("code") String code, @PathVariable("userId") UUID userId);
}
