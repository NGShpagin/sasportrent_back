package ru.saschoolsport.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import ru.saschoolsport.user.entity.Sex;

import java.time.LocalDate;

@Getter
@Setter
public class UpdateProfileRequest {

    @NotBlank(message = "First name is required")
    @Size(min = 2, max = 100, message = "First name must be between 2 and 100 characters")
    @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]+$", message = "First name can only contain letters, spaces and hyphens")
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Size(max = 100, message = "Last name must be less than 100 characters")
    @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]+$", message = "Last name can only contain letters, spaces and hyphens")
    private String lastName;

    @Size(max = 100, message = "Middle name must be less than 100 characters")
    @Pattern(regexp = "^[a-zA-Zа-яА-Я\\s-]*$", message = "Middle name can only contain letters, spaces and hyphens")
    private String middleName;

    @NotNull(message = "sex is required")
    private Sex sex;

    @Past(message = "Birth date must be in the past")
    private LocalDate birthDate;
}
