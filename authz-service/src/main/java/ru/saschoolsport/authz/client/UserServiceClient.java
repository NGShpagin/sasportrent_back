package ru.saschoolsport.authz.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ru.saschoolsport.authz.client.fallback.UserServiceClientFallback;
import ru.saschoolsport.contracts.user.UserDto;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "user-service", configuration = InternalApiKeyFeignConfig.class, fallbackFactory = UserServiceClientFallback.class)
public interface UserServiceClient {

    @GetMapping("/v1/internal/users")
    UserDto getUser(@RequestParam(value = "userId", required = false) UUID id,
                    @RequestParam(value = "email", required = false) String email);
}
