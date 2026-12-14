package ru.saschoolsport.user.service;

import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import ru.saschoolsport.contracts.order.GetOrderNumbers;
import ru.saschoolsport.user.client.OrderServiceClient;
import ru.saschoolsport.user.dto.GetBalanceHistory;
import ru.saschoolsport.user.entity.BalanceHistory;
import ru.saschoolsport.user.entity.User;
import ru.saschoolsport.user.repository.BalanceHistoryRepository;
import ru.saschoolsport.user.repository.UserRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceBalanceHistoryTest {

    private final UUID userId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();

    @Mock UserRepository users;
    @Mock BalanceHistoryRepository history;
    @Mock OrderServiceClient orders;
    @InjectMocks UserService service;

    @Test
    void resolvesDistinctOrdersOnceAndKeepsPageOrder() {
        UUID other = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        page(operation(orderId), operation(other), operation(orderId), operation(null), operation(missing));
        var lookup = new GetOrderNumbers.Request(userId, Set.of(orderId, other, missing));
        when(orders.getOrderNumbers(lookup)).thenReturn(
                new GetOrderNumbers.Response(Map.of(orderId, "P-00123", other, "P-00456")));

        var result = service.getMyBalanceHistory(userId, new GetBalanceHistory.Request(2, 5));

        verify(orders, only()).getOrderNumbers(lookup);
        assertThat(result.pagination().page()).isEqualTo(2);
        assertThat(result.data()).extracting(GetBalanceHistory.Response.OperationDto::orderNumber)
                .containsExactly("P-00123", "P-00456", "P-00123", null, null);
        assertThat(result.data().getLast().orderId()).isEqualTo(missing);
    }

    @Test
    void welcomeBonusSkipsLookup() {
        page(operation(null));
        var result = service.getMyBalanceHistory(userId, new GetBalanceHistory.Request(2, 5));
        assertThat(result.data().getFirst().orderNumber()).isNull();
        verifyNoInteractions(orders);
    }

    @Test
    void unavailableOrdersDoNotHideHistory() {
        page(operation(orderId));
        when(orders.getOrderNumbers(new GetOrderNumbers.Request(userId, Set.of(orderId))))
                .thenThrow(FeignException.ServiceUnavailable.class);
        var result = service.getMyBalanceHistory(userId, new GetBalanceHistory.Request(2, 5));
        assertThat(result.data().getFirst().orderId()).isEqualTo(orderId);
        assertThat(result.data().getFirst().orderNumber()).isNull();
    }

    private void page(BalanceHistory... rows) {
        var pageable = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "createdAt", "operationId"));
        when(users.findByIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(new User()));
        when(history.findAllByUser_Id(userId, pageable)).thenReturn(new PageImpl<>(List.of(rows), pageable, 5 + rows.length));
    }

    private BalanceHistory operation(UUID id) {
        BalanceHistory row = new BalanceHistory();
        row.setOrderId(id);
        return row;
    }
}
