package ru.saschoolsport.authz.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class AddRolePermissions {

    private AddRolePermissions() {
    }

    @Schema(name = "AddRolePermissionsRequest")
    public record Request(
            @NotEmpty(message = "Permissions list must not be empty")
            List<@NotNull(message = "Permission id must not be null") Long> permissions) {
    }

    @Schema(name = "AddRolePermissionsResponse")
    public record Response(
            /** Requested permission ids that do not exist. */
            List<Long> errorPermissions,
            /** Requested permission ids that exist and are now granted to the role. */
            List<Long> successPermissions) {
    }
}
