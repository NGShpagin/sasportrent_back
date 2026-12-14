package ru.saschoolsport.authz.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class UpdateRole {

    private UpdateRole() {
    }

    @Schema(name = "UpdateRoleRequest")
    public record Request(
            @NotBlank(message = "Role name is required")
            @Size(max = 100, message = "Role name must be at most 100 characters")
            String name,
            @Size(max = 200, message = "Description must be at most 200 characters")
            String description,
            @NotNull(message = "Permissions set is required")
            List<Long> permissions) {
    }

    @Schema(name = "UpdateRoleResponse")
    public record Response(
            List<Long> notFoundPermissionIds) {
    }
}
