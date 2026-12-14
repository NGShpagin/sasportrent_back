package ru.saschoolsport.authz.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.authz.entity.Role;
import ru.saschoolsport.web.Pagination;

import java.util.List;
import java.util.UUID;

public final class GetRoles {

    private GetRoles() {
    }

    public record Request(int page, int size, String sortBy, String sortDir, UUID userId) {
    }

    @Schema(name = "PagedRoleResponse")
    @Builder
    public record Response(
            List<PagedRole> data,
            Pagination pagination) {

        public static Response from(Page<Role> page) {
            return Response.builder()
                    .data(page.getContent().stream().map(PagedRole::fromEntity).toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        private record PagedRole(
                Long id,
                String code,
                String name,
                String description) {

            private static PagedRole fromEntity(Role entity) {
                return PagedRole.builder()
                        .id(entity.getId())
                        .code(entity.getCode())
                        .name(entity.getName())
                        .description(entity.getDescription())
                        .build();
            }
        }
    }
}
