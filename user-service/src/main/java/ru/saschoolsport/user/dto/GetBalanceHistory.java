package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.BalanceTransactionType;
import ru.saschoolsport.web.Pagination;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class GetBalanceHistory {

    private GetBalanceHistory() {
    }

    public record Request(int page, int size) {
    }

    @Schema(name = "GetBalanceHistoryResponse")
    @Builder
    public record Response(
            List<OperationDto> data,
            Pagination pagination) {

        public static Response from(Page<BalanceHistory> page) {
            return Response.builder()
                    .data(page.getContent().stream().map(OperationDto::fromEntity).toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        public record OperationDto(
                UUID operationId,
                UUID orderId,
                Integer changeBalancePoints,
                BalanceTransactionType type,
                Integer balanceAfter,
                Instant createdAt) {

            private static OperationDto fromEntity(BalanceHistory history) {
                return OperationDto.builder()
                        .operationId(history.getOperationId())
                        .orderId(history.getOrderId())
                        .changeBalancePoints(history.getChangeBalancePoints())
                        .type(history.getType())
                        .balanceAfter(history.getBalanceAfter())
                        .createdAt(history.getCreatedAt())
                        .build();
            }
        }
    }
}
