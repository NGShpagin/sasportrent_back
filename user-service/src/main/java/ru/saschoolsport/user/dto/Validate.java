package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class Validate {

    private Validate() {
    }

    @Schema(name = "ValidateRequest")
    public record Request(
            @NotBlank(message = "email is required")
            @Email(message = "Invalid email format")
            String email,
            @NotBlank(message = "password is required")
            String password) {

        @Override
        public String toString() {
            return "Validate.Request[redacted]";
        }
    }
}
