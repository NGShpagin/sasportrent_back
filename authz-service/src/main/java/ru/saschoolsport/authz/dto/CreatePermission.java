package ru.saschoolsport.authz.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

public final class CreatePermission {

    private static final String IDENTIFIER = "^[a-z][a-z0-9_-]*$";

    private CreatePermission() {
    }

    @Schema(name = "CreatePermissionRequest")
    @Builder
    public record Request(
            @NotBlank(message = "Resource is required")
            @Size(max = 50, message = "Resource must be at most 50 characters")
            @Pattern(regexp = CreatePermission.IDENTIFIER, message = "Resource must be lowercase letters, digits, '_' or '-', starting with a letter")
            String resource,
            @NotBlank(message = "Action is required")
            @Size(max = 20, message = "Action must be at most 20 characters")
            @Pattern(regexp = CreatePermission.IDENTIFIER, message = "Action must be lowercase letters, digits, '_' or '-', starting with a letter")
            String action,
            @Size(max = 200, message = "Description must be at most 200 characters")
            String description) {
    }
}
