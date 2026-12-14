package ru.saschoolsport.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.saschoolsport.contracts.user.AccruePoints;
import ru.saschoolsport.contracts.user.RestorePoints;
import ru.saschoolsport.contracts.user.SpendPoints;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "user-service", configuration = InternalApiKeyFeignConfig.class)
public interface UserServiceClient {

    @PostMapping("/v1/internal/users/{userId}/points/spend")
    SpendPoints.Response spendPoints(@PathVariable("userId") UUID userId, @RequestBody SpendPoints.Request request);

    @PostMapping("/v1/internal/users/{userId}/points/restore")
    void restorePoints(@PathVariable("userId") UUID userId, @RequestBody RestorePoints.Request request);

    @PostMapping("/v1/internal/users/{userId}/points/accrue")
    AccruePoints.Response accruePoints(@PathVariable("userId") UUID userId, @RequestBody AccruePoints.Request request);
}
