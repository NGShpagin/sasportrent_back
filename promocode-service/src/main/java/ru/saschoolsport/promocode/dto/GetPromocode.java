package ru.saschoolsport.promocode.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import ru.saschoolsport.promocode.entity.Promocode;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public final class GetPromocode {

    private GetPromocode() {
    }

    @Schema(name = "GetPromocodeResponse")
    @Builder
    public record Response(
            UUID id,
            String code,
            Integer percent,
            Boolean isActive,
            LocalDate startDate,
            LocalDate endDate,
            UUID userId,
            Integer maxTotalUsers,
            Map<String, Object> conditions,
            long usedCount,
            Instant createdAt,
            Instant updatedAt) {

        public static Response from(Promocode promocode, long usedCount) {
            return Response.builder()
                    .id(promocode.getId())
                    .code(promocode.getCode())
                    .percent(promocode.getPercent())
                    .isActive(promocode.getIsActive())
                    .startDate(promocode.getStartDate())
                    .endDate(promocode.getEndDate())
                    .userId(promocode.getUserId())
                    .maxTotalUsers(promocode.getMaxTotalUsers())
                    .conditions(promocode.getConditions())
                    .usedCount(usedCount)
                    .createdAt(promocode.getCreatedAt())
                    .updatedAt(promocode.getUpdatedAt())
                    .build();
        }
    }
}
