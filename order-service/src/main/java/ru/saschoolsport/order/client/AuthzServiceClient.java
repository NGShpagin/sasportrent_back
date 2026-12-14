package ru.saschoolsport.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import ru.saschoolsport.contracts.authz.PermissionCheck;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "authz-service", configuration = InternalApiKeyFeignConfig.class)
public interface AuthzServiceClient {

    @GetMapping("/v1/internal/permissions/check")
    PermissionCheck.Response hasPermission(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam("permission") String permission);
}
