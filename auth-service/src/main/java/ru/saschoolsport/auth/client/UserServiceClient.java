package ru.saschoolsport.auth.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import ru.saschoolsport.auth.client.fallback.UserServiceClientFallback;
import ru.saschoolsport.auth.dto.Login;
import ru.saschoolsport.contracts.user.UserDto;
import ru.saschoolsport.web.InternalApiKeyFeignConfig;

import java.util.UUID;

@FeignClient(name = "user-service", configuration = InternalApiKeyFeignConfig.class, fallbackFactory = UserServiceClientFallback.class)
public interface UserServiceClient {

    @PostMapping("/v1/internal/auth/validate")
    UserDto authenticate(@RequestBody Login.Request validateRequest);

    @GetMapping("/v1/internal/users")
    UserDto getUser(@RequestParam(value = "userId", required = false) UUID userId,
                        @RequestParam(value = "email", required = false) String email);
}
