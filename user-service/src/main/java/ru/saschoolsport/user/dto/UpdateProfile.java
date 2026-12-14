package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import ru.saschoolsport.user.entity.Sex;

import java.time.LocalDate;

public final class UpdateProfile {

    private UpdateProfile() {
    }

    @Schema(name = "UpdateProfileRequest")
    @Builder
    public record Request(
            @NotBlank(message = "First name is required")
            @Size(min = 2, max = 100, message = "First name must be between 2 and 100 characters")
            @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]+$", message = "First name can only contain letters, spaces and hyphens")
            String firstName,
            @NotBlank(message = "Last name is required")
            @Size(max = 100, message = "Last name must be less than 100 characters")
            @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]+$", message = "Last name can only contain letters, spaces and hyphens")
            String lastName,
            @Size(max = 100, message = "Middle name must be less than 100 characters")
            @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]*$", message = "Middle name can only contain letters, spaces and hyphens")
            String middleName,
            @NotNull(message = "sex is required")
            Sex sex,
            @Past(message = "Birth date must be in the past")
            LocalDate birthDate) {
    }
}
