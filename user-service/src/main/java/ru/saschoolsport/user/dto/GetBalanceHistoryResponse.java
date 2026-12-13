package ru.saschoolsport.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.BalanceTransactionType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetBalanceHistoryResponse {

    private List<OperationDto> data;
    private Pagination pagination;

    public static GetBalanceHistoryResponse from(Page<BalanceHistory> page) {
        return GetBalanceHistoryResponse.builder()
                .data(page.getContent().stream().map(OperationDto::fromEntity).toList())
                .pagination(Pagination.from(page))
                .build();
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OperationDto {
        private UUID operationId;
        private UUID orderId;
        private Integer changeBalancePoints;
        private BalanceTransactionType type;
        private Integer balanceAfter;
        private Instant createdAt;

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
