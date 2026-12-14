package ru.saschoolsport.authz.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.authz.dto.*;
import ru.saschoolsport.authz.entity.UserPermission;
import ru.saschoolsport.authz.service.PermissionService;
import ru.saschoolsport.authz.service.RoleService;
import ru.saschoolsport.authz.service.UserRoleService;
import ru.saschoolsport.contracts.authz.PermissionCheck;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class AuthorizationController {

    private final PermissionService permissionService;
    private final RoleService roleService;
    private final UserRoleService userRoleService;

    @PostMapping("/v1/roles")
    public ResponseEntity<RoleDto> createRole(@Valid @RequestBody CreateRole.Request request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(RoleDto.fromEntity(roleService.createRole(
                        request.code(),
                        request.name(),
                        request.description()
                )));
    }

    @PutMapping("/v1/roles/{id}")
    public ResponseEntity<UpdateRole.Response> updateRole(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateRole.Request request
    ) {
        List<Long> notFoundIds = roleService.updateRole(id, request);
        return ResponseEntity.ok(new UpdateRole.Response(notFoundIds));
    }

    @GetMapping("/v1/roles")
    public ResponseEntity<GetRoles.Response> getRoles(@RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
                                                      @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir,
                                                      @RequestParam(value = "page", defaultValue = "1") int page,
                                                      @RequestParam(value = "size", defaultValue = "10") int size,
                                                      @RequestParam(required = false, name = "user_id") UUID userId) {
        var request = new GetRoles.Request(page, size, sortBy, sortDir, userId);
        return ResponseEntity.ok(GetRoles.Response.from(roleService.getRoles(request)));
    }

    @GetMapping("/v1/internal/roles")
    public ResponseEntity<List<RoleDto>> getUserRoles(@RequestParam(name = "user_id") UUID userId) {
        return ResponseEntity.ok(RoleDto.fromEntities(roleService.getUserRoles(userId)));
    }

    /** Used by user-service after registration; no user-service round-trip (userId is already known). */
    @PutMapping("/v1/internal/roles/{code}/users/{userId}")
    public ResponseEntity<Void> assignRoleByCode(
            @PathVariable("code") String code,
            @PathVariable("userId") UUID userId) {
        userRoleService.assignRoleByCode(userId, code);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/permissions")
    public ResponseEntity<UserPermissionDto> createPermission(@Valid @RequestBody CreatePermission.Request request) {
        UserPermission created = permissionService.createPermission(
                request.resource(), request.action(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserPermissionDto.fromEntity(created));
    }

    @PostMapping("/v1/roles/{id}/permissions")
    public ResponseEntity<AddRolePermissions.Response> addRolePermissions(
            @PathVariable("id") Long roleId,
            @Valid @RequestBody AddRolePermissions.Request request
    ) {
        Set<Long> requested = new LinkedHashSet<>(request.permissions());
        List<Long> notFound = roleService.addRolePermissions(roleId, requested);
        List<Long> granted = requested.stream().filter(id -> !notFound.contains(id)).toList();
        return ResponseEntity.ok(new AddRolePermissions.Response(notFound, granted));
    }

    /** Idempotent: assigning an already assigned role succeeds with 204. */
    @PutMapping("/v1/roles/{roleId}/users/{userId}")
    public ResponseEntity<Void> assignRole(@PathVariable("roleId") Long roleId,
                                           @PathVariable("userId") UUID userId) {
        userRoleService.assignRole(userId, roleId);
        return ResponseEntity.noContent().build();
    }

    /** Idempotent: revoking a role the user does not have succeeds with 204. */
    @DeleteMapping("/v1/roles/{roleId}/users/{userId}")
    public ResponseEntity<Void> revokeRole(@PathVariable("roleId") Long roleId,
                                           @PathVariable("userId") UUID userId) {
        userRoleService.revokeRole(userId, roleId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/v1/permissions")
    public ResponseEntity<List<UserPermissionDto>> getPermissions(
            @RequestParam(required = false, name = "user_id") UUID userId,
            @RequestParam(required = false, name = "role_id") Long roleId,
            @RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir) {
        return ResponseEntity.ok(UserPermissionDto.fromEntities(permissionService.getPermissions(userId, roleId, sortBy, sortDir)));
    }

    @GetMapping("/v1/me/permissions")
    public ResponseEntity<List<UserPermissionDto>> getCurrentUserPermissions(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir) {
        return ResponseEntity.ok(UserPermissionDto.fromEntities(permissionService.getPermissions(userId, null, sortBy, sortDir)));
    }

    @GetMapping("/v1/internal/permissions")
    public ResponseEntity<List<String>> getUserPermissionNames(@RequestParam(value = "user_id") UUID userId) {
        return ResponseEntity.ok(permissionService.getPermissions(userId, null, "name", "asc")
                .stream()
                .map(permission -> permission.getName())
                .toList());
    }

    @GetMapping("/v1/roles/{id}")
    public ResponseEntity<RoleDto> getRoleById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(RoleDto.fromEntity(roleService.getRoleById(id)));
    }

    @GetMapping("/v1/internal/roles/users")
    public ResponseEntity<List<UUID>> getUserIdsByRoles(@RequestParam(value = "role_names") List<String> roles) {
        return ResponseEntity.ok(userRoleService.getUserIdsByRoles(roles));
    }

    @DeleteMapping("/v1/roles/{id}")
    public ResponseEntity<Void> deleteRoleById(@PathVariable("id") Long id) {
        roleService.deleteRoleById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/v1/internal/permissions/check")
    public ResponseEntity<PermissionCheck.Response> hasPermission(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam("permission") String permission
    ) {
        return ResponseEntity.ok(new PermissionCheck.Response(permissionService.hasPermission(userId, permission)));
    }
}
