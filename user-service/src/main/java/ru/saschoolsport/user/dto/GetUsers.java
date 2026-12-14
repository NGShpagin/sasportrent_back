package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.contracts.user.UserDto;
import ru.saschoolsport.user.entity.User;
import ru.saschoolsport.user.mapper.UserMapper;
import ru.saschoolsport.web.Pagination;

import java.util.List;

public final class GetUsers {

    private GetUsers() {
    }

    public record Request(int page, int size, String sortBy, String sortDir) {
    }

    @Schema(name = "PagedUserResponse")
    @Builder
    public record Response(
            List<UserDto> data,
            Pagination pagination) {

        public static Response from(Page<User> page) {
            return Response.builder()
                    .data(page.getContent().stream().map(UserMapper::fromEntity).toList())
                    .pagination(Pagination.from(page))
                    .build();
        }
    }
}
