package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Builder;
import ru.saschoolsport.user.entity.Sex;
import ru.saschoolsport.user.entity.User;

import java.time.LocalDate;
import java.util.UUID;

public final class Register {

    private Register() {
    }

    @Schema(name = "RegisterRequest")
    @Builder
    public record Request(
            @NotBlank(message = "email is required")
            @Email(message = "Invalid email format")
            @Size(max = 255, message = "Email must be less than 255 characters")
            String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
            @Pattern(
                    regexp = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=]).*$",
                    message = "Password must contain at least one digit, one lowercase, one uppercase letter, and one special character"
            )
            String password,
            @NotBlank(message = "Password confirmation is required")
            String confirmPassword,
            @NotBlank(message = "First name is required")
            @Size(min = 2, max = 100, message = "First name must be between 2 and 100 characters")
            @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]+$", message = "First name can only contain letters, spaces and hyphens")
            String firstName,
            @NotBlank(message = "Last name is required")
            @Size(max = 100, message = "Last name must be less than 100 characters")
            @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]*$", message = "Last name can only contain letters, spaces and hyphens")
            String lastName,
            @Size(max = 100, message = "Middle name must be less than 100 characters")
            @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]*$", message = "Middle name can only contain letters, spaces and hyphens")
            String middleName,
            @NotNull(message = "sex is required")
            Sex sex,
            @Past(message = "Birth date must be in the past")
            LocalDate birthDate) {

        @AssertTrue(message = "Passwords do not match")
        public boolean isPasswordMatching() {
            return password != null && password.equals(confirmPassword);
        }

        @Override
        public String toString() {
            return "Register.Request[redacted]";
        }
    }

    @Schema(name = "RegisterResponse")
    @Builder
    public record Response(
            UUID id,
            String email) {

        public static Response fromEntity(User user) {
            return Response.builder()
                    .id(user.getId())
                    .email(user.getEmail())
                    .build();
        }
    }
}
