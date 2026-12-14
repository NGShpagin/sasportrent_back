package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public final class UpdateUser {

    private UpdateUser() {
    }

    @Schema(name = "UpdateUserRequest")
    public record Request(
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
            @Email(message = "Invalid email format")
            @Size(max = 255, message = "Email must be less than 255 characters")
            String email,
            @Past(message = "Birth date must be in the past")
            LocalDate birthDate) {
    }
}
