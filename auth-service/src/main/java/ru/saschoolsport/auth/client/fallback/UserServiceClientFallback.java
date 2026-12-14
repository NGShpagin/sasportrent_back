package ru.saschoolsport.auth.client.fallback;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.saschoolsport.auth.client.UserServiceClient;
import ru.saschoolsport.auth.dto.Login;
import ru.saschoolsport.auth.exception.ServiceUnavailableException;
import ru.saschoolsport.contracts.user.UserDto;

@Slf4j
@Component
public class UserServiceClientFallback implements FallbackFactory<UserServiceClient> {

    @Override
    public UserServiceClient create(Throwable cause) {
        log.error("user-service unavailable: {}", cause.getMessage());
        return new UserServiceClient() {
            @Override
            public UserDto authenticate(
                    Login.Request request) {
                if (cause instanceof FeignException.NotFound) throw (FeignException.NotFound) cause;
                if (cause instanceof FeignException.Unauthorized) throw (FeignException.Unauthorized) cause;
                throw new ServiceUnavailableException("user-service is unavailable", cause);
            }

            @Override
            public UserDto getUser(java.util.UUID userId, String email) {
                if (cause instanceof FeignException.NotFound) throw (FeignException.NotFound) cause;
                throw new ServiceUnavailableException("user-service is unavailable", cause);
            }
        };
    }
}
