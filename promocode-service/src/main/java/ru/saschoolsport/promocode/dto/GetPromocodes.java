package ru.saschoolsport.promocode.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.promocode.entity.Promocode;
import ru.saschoolsport.web.Pagination;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class GetPromocodes {

    private GetPromocodes() {
    }

    public record Request(int page, int size, String sortBy, String sortDir) {
    }

    @Schema(name = "GetPromocodesResponse")
    @Builder
    public record Response(
            List<PromocodeDto> data,
            Pagination pagination) {

        public static Response from(Page<Promocode> page) {
            return Response.builder()
                    .data(page.getContent().stream().map(PromocodeDto::fromEntity).toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        public record PromocodeDto(
                UUID id,
                String code,
                Integer percent,
                Boolean isActive,
                LocalDate startDate,
                LocalDate endDate,
                UUID userId) {

            private static PromocodeDto fromEntity(Promocode promocode) {
                return PromocodeDto.builder()
                        .id(promocode.getId())
                        .code(promocode.getCode())
                        .percent(promocode.getPercent())
                        .isActive(promocode.getIsActive())
                        .startDate(promocode.getStartDate())
                        .endDate(promocode.getEndDate())
                        .userId(promocode.getUserId())
                        .build();
            }
        }
    }
}
