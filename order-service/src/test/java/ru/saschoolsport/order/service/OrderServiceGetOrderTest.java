package ru.saschoolsport.order.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import ru.saschoolsport.order.client.AuthzServiceClient;
import ru.saschoolsport.order.client.CartServiceClient;
import ru.saschoolsport.order.client.CatalogServiceClient;
import ru.saschoolsport.order.client.PromocodeServiceClient;
import ru.saschoolsport.order.client.UserServiceClient;
import ru.saschoolsport.order.dto.GetModelsInfoInternalResponse;
import ru.saschoolsport.order.dto.GetOrderByIdResponse;
import ru.saschoolsport.order.dto.GetOrdersResponse;
import ru.saschoolsport.order.dto.PermissionCheckResponse;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.exception.ForbiddenException;
import ru.saschoolsport.order.repository.OrderItemRepository;
import ru.saschoolsport.order.repository.OrderRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceGetOrderTest {

    private static final UUID ORDER_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock CartServiceClient cartServiceClient;
    @Mock CatalogServiceClient catalogServiceClient;
    @Mock PromocodeServiceClient promocodeServiceClient;
    @Mock UserServiceClient userServiceClient;
    @Mock AuthzServiceClient authzServiceClient;

    OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(
                orderRepository,
                orderItemRepository,
                cartServiceClient,
                catalogServiceClient,
                promocodeServiceClient,
                userServiceClient,
                authzServiceClient,
                new TransactionTemplate(new PlatformTransactionManager() {
                    @Override
                    public TransactionStatus getTransaction(TransactionDefinition definition) {
                        return new SimpleTransactionStatus();
                    }

                    @Override
                    public void commit(TransactionStatus status) {
                    }

                    @Override
                    public void rollback(TransactionStatus status) {
                    }
                }));
    }

    @Test
    void getOrderById_returnsTheOwnersOrderWithoutCheckingStaffPermission() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(orderItemRepository.findAllByOrder_Id(ORDER_ID)).thenReturn(List.of());

        GetOrderByIdResponse response = service.getOrderById(ORDER_ID, OWNER_ID);

        assertThat(response.getUserId()).isEqualTo(OWNER_ID);
        verifyNoInteractions(authzServiceClient);
    }

    @Test
    void getOrderById_returnsAnotherUsersOrderToSomeoneWhoCanReadAllOrders() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(orderItemRepository.findAllByOrder_Id(ORDER_ID)).thenReturn(List.of());
        when(authzServiceClient.hasPermission(OTHER_ID, "order-service.orders.read"))
                .thenReturn(new PermissionCheckResponse(true));

        GetOrderByIdResponse response = service.getOrderById(ORDER_ID, OTHER_ID);

        assertThat(response.getUserId()).isEqualTo(OWNER_ID);
    }

    @Test
    void getOrderById_rejectsAnotherUsersOrder() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(authzServiceClient.hasPermission(OTHER_ID, "order-service.orders.read"))
                .thenReturn(new PermissionCheckResponse(false));

        assertThatThrownBy(() -> service.getOrderById(ORDER_ID, OTHER_ID))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Order belongs to another user");
        verify(orderItemRepository, never()).findAllByOrder_Id(ORDER_ID);
    }

    @Test
    void getMyOrders_keepsOnlyTheRequestedStatuses() {
        List<OrderStatus> active = List.of(OrderStatus.RESERVED, OrderStatus.ISSUED, OrderStatus.OVERDUE);
        when(orderRepository.findAllByUserIdAndOrderStatusIn(eq(OWNER_ID), eq(active), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        GetOrdersResponse response = service.getMyOrders(OWNER_ID, 1, 20, "createdAt", "desc", active);

        assertThat(response.getData()).isEmpty();
        verify(orderRepository, never()).findAllByUserId(any(), any());
    }

    @Test
    void getMyOrders_withoutStatusesReturnsEveryOrderOfTheUser() {
        when(orderRepository.findAllByUserId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getMyOrders(OWNER_ID, 1, 20, "createdAt", "desc", List.of());

        verify(orderRepository, never()).findAllByUserIdAndOrderStatusIn(any(), any(), any());
    }

    @Test
    void getOrderById_fillsImageLinkFromCatalogWhenTheOrderDidNotStoreOne() {
        UUID modelId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        OrderItem item = new OrderItem();
        item.setCatalogModelId(modelId);
        item.setPlannedQuantity(1);
        item.setItemInclude(Map.of("itemName", "Bauer Supreme M5"));
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(orderItemRepository.findAllByOrder_Id(ORDER_ID)).thenReturn(List.of(item));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(GetModelsInfoInternalResponse.builder()
                .models(List.of(GetModelsInfoInternalResponse.ModelDto.builder()
                        .id(modelId)
                        .imageLink("https://s3.example/models/bauer.jpg")
                        .build()))
                .build());

        GetOrderByIdResponse response = service.getOrderById(ORDER_ID, OWNER_ID);

        assertThat(response.getItems().get(0).getItemInclude().getImageLink())
                .isEqualTo("https://s3.example/models/bauer.jpg");
        verify(catalogServiceClient).getModelsInfo(any());
    }

    @Test
    void getOrderById_usesTheStoredImageLink() {
        UUID modelId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        OrderItem item = new OrderItem();
        item.setCatalogModelId(modelId);
        item.setPlannedQuantity(1);
        item.setItemInclude(Map.of(
                "itemName", "Bauer Supreme M5",
                "imageLink", "https://s3.example/models/stored.jpg"));
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(orderItemRepository.findAllByOrder_Id(ORDER_ID)).thenReturn(List.of(item));

        GetOrderByIdResponse response = service.getOrderById(ORDER_ID, OWNER_ID);

        assertThat(response.getItems().get(0).getItemInclude().getImageLink())
                .isEqualTo("https://s3.example/models/stored.jpg");
        verify(catalogServiceClient, never()).getModelsInfo(any());
    }

    @Test
    void getOrderById_missingOrderIsNotFound() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOrderById(ORDER_ID, OWNER_ID))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Order not found");
        verifyNoInteractions(authzServiceClient);
    }

    private static Order order(UUID userId) {
        Order order = new Order();
        order.setId(ORDER_ID);
        order.setUserId(userId);
        order.setOrderNumber("P-AAAAAAAA");
        return order;
    }
}
