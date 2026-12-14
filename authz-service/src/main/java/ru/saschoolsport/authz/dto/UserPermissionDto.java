package ru.saschoolsport.authz.dto;

import lombok.Builder;
import ru.saschoolsport.authz.entity.UserPermission;

import java.time.Instant;
import java.util.List;

@Builder
public record UserPermissionDto(
        Long id,
        String name,
        String description,
        String resource,
        String action,
        Instant createdAt) {

    public static UserPermissionDto fromEntity(UserPermission permission) {
        return UserPermissionDto.builder()
                .id(permission.getId())
                .name(permission.getName())
                .description(permission.getDescription())
                .resource(permission.getResource())
                .action(permission.getAction())
                .createdAt(permission.getCreatedAt())
                .build();
    }

    public static List<UserPermissionDto> fromEntities(List<UserPermission> userPermissions) {
        return userPermissions.stream()
                .map(UserPermissionDto::fromEntity)
                .toList();
    }
}
