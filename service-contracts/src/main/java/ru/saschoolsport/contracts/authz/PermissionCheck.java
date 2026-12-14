package ru.saschoolsport.contracts.authz;

import io.swagger.v3.oas.annotations.media.Schema;

public final class PermissionCheck {

    private PermissionCheck() {
    }

    @Schema(name = "PermissionCheckResponse")
    public record Response(
            boolean hasPermission) {
    }
}
