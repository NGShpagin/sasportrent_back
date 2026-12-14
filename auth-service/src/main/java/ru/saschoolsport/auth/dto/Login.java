package ru.saschoolsport.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class Login {

    private Login() {
    }

    @Schema(name = "LoginRequest")
    public record Request(
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,
            @NotBlank(message = "Password is required")
            String password) {

        @Override
        public String toString() {
            return "Login.Request[redacted]";
        }
    }

    @Schema(name = "LoginResponse")
    public record Response(
            String accessToken,
            String refreshToken) {

        @Override
        public String toString() {
            return "Login.Response[redacted]";
        }
    }
}
