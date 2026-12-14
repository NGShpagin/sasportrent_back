package ru.saschoolsport.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.BalanceTransactionType;
import ru.saschoolsport.web.Pagination;

import java.time.Instant;
import java.util.List;
import java.util.Map;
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

        public static Response from(Page<BalanceHistory> page, Map<UUID, String> numbers) {
            return Response.builder()
                    .data(page.stream()
                            .map(row -> OperationDto.fromEntity(row, row.getOrderId() == null ? null : numbers.get(row.getOrderId())))
                            .toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        public record OperationDto(
                UUID operationId,
                UUID orderId,
                String orderNumber,
                Integer changeBalancePoints,
                BalanceTransactionType type,
                Integer balanceAfter,
                Instant createdAt) {

            private static OperationDto fromEntity(BalanceHistory history, String orderNumber) {
                return OperationDto.builder()
                        .operationId(history.getOperationId())
                        .orderId(history.getOrderId())
                        .orderNumber(orderNumber)
                        .changeBalancePoints(history.getChangeBalancePoints())
                        .type(history.getType())
                        .balanceAfter(history.getBalanceAfter())
                        .createdAt(history.getCreatedAt())
                        .build();
            }
        }
    }
}
