package ru.saschoolsport.order.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ru.saschoolsport.contracts.authz.PermissionCheck;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;
import ru.saschoolsport.contracts.order.GetOrderNumbers;
import ru.saschoolsport.order.client.AuthzServiceClient;
import ru.saschoolsport.order.client.CatalogServiceClient;
import ru.saschoolsport.order.dto.GetOrderById;
import ru.saschoolsport.order.dto.GetOrders;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.exception.ForbiddenException;
import ru.saschoolsport.order.repository.OrderItemRepository;
import ru.saschoolsport.order.repository.OrderRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
    @Mock CatalogServiceClient catalogServiceClient;
    @Mock AuthzServiceClient authzServiceClient;

    OrderQueryService service;

    @BeforeEach
    void setUp() {
        service = new OrderQueryService(
                orderRepository, orderItemRepository,
                catalogServiceClient, authzServiceClient);
    }

    @Test
    void orderNumbersAreScopedToOwnerWithoutLoadingItems() {
        var ids = Set.of(ORDER_ID, UUID.randomUUID());
        when(orderRepository.findByUserIdAndIdIn(OWNER_ID, ids))
                .thenReturn(List.of(new OrderRepository.OrderNumber(ORDER_ID, "P-00123")));

        var result = service.getOrderNumbers(new GetOrderNumbers.Request(OWNER_ID, ids));

        assertThat(result.numbers()).isEqualTo(Map.of(ORDER_ID, "P-00123"));
        verifyNoInteractions(orderItemRepository, catalogServiceClient);
    }

    @Test
    void getOrderById_returnsTheOwnersOrderWithoutCheckingStaffPermission() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(orderItemRepository.findAllByOrder_Id(ORDER_ID)).thenReturn(List.of());

        GetOrderById.Response response = service.getOrderById(ORDER_ID, OWNER_ID);

        assertThat(response.userId()).isEqualTo(OWNER_ID);
        verifyNoInteractions(authzServiceClient);
    }

    @Test
    void getOrderById_returnsAnotherUsersOrderToSomeoneWhoCanReadAllOrders() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(orderItemRepository.findAllByOrder_Id(ORDER_ID)).thenReturn(List.of());
        when(authzServiceClient.hasPermission(OTHER_ID, "order-service.orders.read"))
                .thenReturn(new PermissionCheck.Response(true));

        GetOrderById.Response response = service.getOrderById(ORDER_ID, OTHER_ID);

        assertThat(response.userId()).isEqualTo(OWNER_ID);
    }

    @Test
    void getOrderById_rejectsAnotherUsersOrder() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OWNER_ID)));
        when(authzServiceClient.hasPermission(OTHER_ID, "order-service.orders.read"))
                .thenReturn(new PermissionCheck.Response(false));

        assertThatThrownBy(() -> service.getOrderById(ORDER_ID, OTHER_ID))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Order belongs to another user");
        verify(orderItemRepository, never()).findAllByOrder_Id(ORDER_ID);
    }

    @Test
    void searchesByFullNumberBeforePagination() {
        var page = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var numbers = java.util.Set.of("P-00123");
        when(orderRepository.findByOrderNumberIn(numbers, page)).thenReturn(new PageImpl<>(List.of()));
        var response = service.getOrders(new GetOrders.Request(1, 1, "createdAt", "desc", " p-00123 "));
        assertThat(response.data()).isEmpty();
        verify(orderRepository).findByOrderNumberIn(numbers, page);
        verify(orderRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    void listsUseIdAsTieBreakerInTheRequestedDirection() {
        var byCreation = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var byUpdate = PageRequest.of(1, 10, Sort.by(Sort.Direction.ASC, "updatedAt", "id"));
        when(orderRepository.findAllByUserId(OWNER_ID, byCreation)).thenReturn(new PageImpl<>(List.of()));
        when(orderRepository.findAll(byUpdate)).thenReturn(new PageImpl<>(List.of()));

        service.getMyOrders(OWNER_ID, new GetOrders.Request(1, 20, "created_at", "desc"), null);
        service.getOrders(new GetOrders.Request(2, 10, null, "asc"));

        verify(orderRepository).findAllByUserId(OWNER_ID, byCreation);
        verify(orderRepository).findAll(byUpdate);
    }

    @Test
    void getMyOrders_keepsOnlyTheRequestedStatuses() {
        List<OrderStatus> active = List.of(OrderStatus.RESERVED, OrderStatus.ISSUED, OrderStatus.OVERDUE);
        when(orderRepository.findAllByUserIdAndOrderStatusIn(eq(OWNER_ID), eq(active), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        GetOrders.Response response = service.getMyOrders(OWNER_ID, new GetOrders.Request(1, 20, "createdAt", "desc"), active);

        assertThat(response.data()).isEmpty();
        verify(orderRepository, never()).findAllByUserId(any(), any());
    }

    @Test
    void getMyOrders_withoutStatusesReturnsEveryOrderOfTheUser() {
        when(orderRepository.findAllByUserId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getMyOrders(OWNER_ID, new GetOrders.Request(1, 20, "createdAt", "desc"), List.of());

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
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(GetModelsInfo.Response.builder()
                .models(List.of(GetModelsInfo.Response.ModelDto.builder()
                        .id(modelId)
                        .imageLink("https://s3.example/models/bauer.jpg")
                        .build()))
                .build());

        GetOrderById.Response response = service.getOrderById(ORDER_ID, OWNER_ID);

        assertThat(response.items().get(0).itemInclude().imageLink())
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

        GetOrderById.Response response = service.getOrderById(ORDER_ID, OWNER_ID);

        assertThat(response.items().get(0).itemInclude().imageLink())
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
