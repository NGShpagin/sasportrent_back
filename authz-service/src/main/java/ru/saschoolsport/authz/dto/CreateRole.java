package ru.saschoolsport.authz.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

public final class CreateRole {

    private CreateRole() {
    }

    @Schema(name = "CreateRoleRequest")
    @Builder
    public record Request(
            @NotBlank(message = "Role code is required")
            @Size(max = 50, message = "Role code must be at most 50 characters")
            String code,
            @NotBlank(message = "Role name is required")
            @Size(max = 100, message = "Role name must be at most 100 characters")
            String name,
            @Size(max = 200, message = "Description must be at most 200 characters")
            String description) {
    }
}
