package ru.saschoolsport.authz.dto;

import lombok.Builder;
import ru.saschoolsport.authz.entity.Role;

import java.util.List;

@Builder
public record RoleDto(
        Long id,
        String code,
        String name,
        String description,
        List<UserPermissionDto> permissions) {

    public static RoleDto fromEntity(Role role) {
        List<UserPermissionDto> permissionDtos = role.getPermissions() == null
                ? List.of()
                : role.getPermissions().stream()
                .map(UserPermissionDto::fromEntity)
                .toList();

        return RoleDto.builder()
                .id(role.getId())
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .permissions(permissionDtos)
                .build();
    }

    public static List<RoleDto> fromEntities(List<Role> roles) {
        return roles.stream()
                .map(RoleDto::fromEntity)
                .toList();
    }
}
