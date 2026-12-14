package ru.saschoolsport.order.service;

import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import ru.saschoolsport.order.dto.CheckModelAvailabilityResponse;
import ru.saschoolsport.order.dto.CreateOrderRequest;
import ru.saschoolsport.order.dto.CreateOrderResponse;
import ru.saschoolsport.order.dto.GetModelsInfoInternalResponse;
import ru.saschoolsport.order.dto.GetPickupPointResponse;
import ru.saschoolsport.order.dto.InternalGetUserCartResponse;
import ru.saschoolsport.order.dto.ReleasePromocodeRequest;
import ru.saschoolsport.order.dto.RestorePointsRequest;
import ru.saschoolsport.order.dto.SpendPointsRequest;
import ru.saschoolsport.order.dto.SpendPointsResponse;
import ru.saschoolsport.order.dto.UsePromocodeRequest;
import ru.saschoolsport.order.dto.UsePromocodeResponse;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.repository.OrderItemRepository;
import ru.saschoolsport.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceCreateOrderTest {

    private static final UUID USER_ID = UUID.fromString("f48a7be1-4bb3-4d85-a3b7-7f9dc7a468ac");
    private static final UUID CART_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
    private static final UUID PICKUP_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID MODEL_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID CATEGORY_ID = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID PROMO_ID = UUID.fromString("70000000-0000-4000-8000-000000000001");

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
        PlatformTransactionManager transactions = new PlatformTransactionManager() {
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
        };
        service = new OrderService(
                orderRepository,
                orderItemRepository,
                cartServiceClient,
                catalogServiceClient,
                promocodeServiceClient,
                userServiceClient,
                authzServiceClient,
                new TransactionTemplate(transactions));
        lenient().when(orderRepository.nextOrderNumber()).thenReturn(1L);
        lenient().when(catalogServiceClient.checkModelAvailability(any()))
                .thenReturn(new CheckModelAvailabilityResponse(
                        List.of(new CheckModelAvailabilityResponse.AvailableModel(MODEL_ID)),
                        List.of()));
    }

    @Test
    void createOrder_appliesLineTotalDiscountAndLeavesKopecksAfterPoints() {
        when(cartServiceClient.internalGetUserCart(USER_ID)).thenReturn(cart(2, 3));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(catalog(new BigDecimal("10.15")));
        when(catalogServiceClient.getPickupPointById(PICKUP_ID)).thenReturn(pickupPoint());
        when(promocodeServiceClient.usePromocode(any())).thenReturn(
                new UsePromocodeResponse(PROMO_ID, 10, new BigDecimal("6.09"), List.of()));
        when(userServiceClient.spendPoints(any(), any())).thenReturn(new SpendPointsResponse(54, 0));

        CreateOrderResponse response = service.createOrder(request("SPRING", true), USER_ID);

        ArgumentCaptor<UsePromocodeRequest> promoCaptor = ArgumentCaptor.forClass(UsePromocodeRequest.class);
        verify(promocodeServiceClient).usePromocode(promoCaptor.capture());
        UsePromocodeRequest.Line line = promoCaptor.getValue().getLines().get(0);
        assertThat(line.getLineAmount()).isEqualByComparingTo("60.90");
        assertThat(line.getQuantity()).isEqualTo(2);
        assertThat(line.getModelId()).isEqualTo(MODEL_ID);
        assertThat(line.getCategoryId()).isEqualTo(CATEGORY_ID);

        ArgumentCaptor<SpendPointsRequest> pointsCaptor = ArgumentCaptor.forClass(SpendPointsRequest.class);
        verify(userServiceClient).spendPoints(org.mockito.ArgumentMatchers.eq(USER_ID), pointsCaptor.capture());
        assertThat(pointsCaptor.getValue().getMaxPoints()).isEqualTo(54);

        Order saved = savedOrder();
        assertThat(saved.getFixedTotalPrice()).isEqualByComparingTo("60.90");
        assertThat(saved.getDiscountAmount()).isEqualByComparingTo("6.09");
        assertThat(saved.getUsedPoints()).isEqualTo(54);
        assertThat(saved.getAmountToPay()).isEqualByComparingTo("0.81");
        assertThat(saved.getPromocodeId()).isEqualTo(PROMO_ID);
        assertThat(saved.getOrderNumber()).isEqualTo("P-00001");
        assertThat(saved.getOrderStatus()).isEqualTo(OrderStatus.RESERVED);
        assertThat(saved.getPlannedRentalDurationHours()).isEqualTo(3);
        assertThat(saved.getPickupPointId()).isEqualTo(PICKUP_ID);

        OrderItem item = savedItems().get(0);
        assertThat(item.getPlannedQuantity()).isEqualTo(2);
        assertThat(item.getItemInclude()).containsEntry("itemName", "Fischer RC4 Race");
        assertThat((BigDecimal) item.getItemInclude().get("pricePerHour")).isEqualByComparingTo("10.15");
        assertThat(item.getItemInclude()).containsEntry("imageLink", "https://s3.example/models/fischer.jpg");

        assertThat(response.getFixedTotalPrice()).isEqualByComparingTo("60.90");
        assertThat(response.getDiscountAmount()).isEqualByComparingTo("6.09");
        assertThat(response.getUsedPoints()).isEqualTo(54);
        assertThat(response.getAmountToPay()).isEqualByComparingTo("0.81");
        verify(cartServiceClient).clearCart(USER_ID);
        verify(promocodeServiceClient, never()).releasePromocode(any());
        verify(userServiceClient, never()).restorePoints(any(), any());
    }

    @Test
    void createOrder_withoutPromoOrPointsChargesTheFullTotal() {
        when(cartServiceClient.internalGetUserCart(USER_ID)).thenReturn(cart(1, 2));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(catalog(new BigDecimal("100.00")));
        when(catalogServiceClient.getPickupPointById(PICKUP_ID)).thenReturn(pickupPoint());

        CreateOrderResponse response = service.createOrder(request(null, false), USER_ID);

        Order saved = savedOrder();
        assertThat(saved.getFixedTotalPrice()).isEqualByComparingTo("200.00");
        assertThat(saved.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(saved.getUsedPoints()).isZero();
        assertThat(saved.getAmountToPay()).isEqualByComparingTo("200.00");
        assertThat(saved.getPromocodeId()).isNull();
        assertThat(response.getAmountToPay()).isEqualByComparingTo("200.00");
        verifyNoInteractions(promocodeServiceClient, userServiceClient);
        verify(cartServiceClient).clearCart(USER_ID);
    }

    @Test
    void unavailableModel_doesNotSaveTheOrder() {
        when(cartServiceClient.internalGetUserCart(USER_ID)).thenReturn(cart(1, 2));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(catalog(new BigDecimal("100.00")));
        when(catalogServiceClient.getPickupPointById(PICKUP_ID)).thenReturn(pickupPoint());
        when(catalogServiceClient.checkModelAvailability(any()))
                .thenReturn(new CheckModelAvailabilityResponse(
                        List.of(),
                        List.of(new CheckModelAvailabilityResponse.UnavailableModel(MODEL_ID, "unavailable at point"))));

        assertThatThrownBy(() -> service.createOrder(request(null, false), USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(MODEL_ID + ": unavailable at point");

        verify(orderRepository, never()).save(any());
        verify(cartServiceClient, never()).clearCart(any());
        verifyNoInteractions(promocodeServiceClient, userServiceClient);
    }

    @Test
    void rejectedPromocode_doesNotSaveSpendOrClearTheCart() {
        when(cartServiceClient.internalGetUserCart(USER_ID)).thenReturn(cart(1, 1));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(catalog(new BigDecimal("350.00")));
        when(catalogServiceClient.getPickupPointById(PICKUP_ID)).thenReturn(pickupPoint());
        when(promocodeServiceClient.usePromocode(any()))
                .thenThrow(feign(400, "Promocode is not active"));

        assertThatThrownBy(() -> service.createOrder(request("SPRING", true), USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Promocode is not active");

        verify(orderRepository, never()).save(any());
        verify(userServiceClient, never()).spendPoints(any(), any());
        verify(cartServiceClient, never()).clearCart(any());
        verify(promocodeServiceClient, never()).releasePromocode(any());
        verify(userServiceClient, never()).restorePoints(any(), any());
    }

    @Test
    void cartClearFailure_removesTheOrderAndReturnsPromoAndPoints() {
        when(cartServiceClient.internalGetUserCart(USER_ID)).thenReturn(cart(1, 2));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(catalog(new BigDecimal("100.00")));
        when(catalogServiceClient.getPickupPointById(PICKUP_ID)).thenReturn(pickupPoint());
        when(promocodeServiceClient.usePromocode(any())).thenReturn(
                new UsePromocodeResponse(PROMO_ID, 10, new BigDecimal("20.00"), List.of()));
        when(userServiceClient.spendPoints(any(), any())).thenReturn(new SpendPointsResponse(50, 10));
        doThrow(feign(503, "unavailable")).when(cartServiceClient).clearCart(USER_ID);

        assertThatThrownBy(() -> service.createOrder(request("SPRING", true), USER_ID))
                .isInstanceOf(FeignException.class);

        Order saved = savedOrder();
        assertThat(saved.getAmountToPay()).isEqualByComparingTo("130.00");

        verify(orderItemRepository).deleteAllByOrder_Id(saved.getId());
        verify(orderRepository).deleteById(saved.getId());

        ArgumentCaptor<ReleasePromocodeRequest> releaseCaptor = ArgumentCaptor.forClass(ReleasePromocodeRequest.class);
        verify(promocodeServiceClient).releasePromocode(releaseCaptor.capture());
        assertThat(releaseCaptor.getValue().getPromocodeId()).isEqualTo(PROMO_ID);
        assertThat(releaseCaptor.getValue().getUserId()).isEqualTo(USER_ID);

        ArgumentCaptor<RestorePointsRequest> restoreCaptor = ArgumentCaptor.forClass(RestorePointsRequest.class);
        verify(userServiceClient).restorePoints(org.mockito.ArgumentMatchers.eq(USER_ID), restoreCaptor.capture());
        assertThat(restoreCaptor.getValue().getPoints()).isEqualTo(50);
        assertThat(restoreCaptor.getValue().getOrderId()).isEqualTo(saved.getId());

        InOrder sequence = inOrder(
                orderRepository, orderItemRepository, cartServiceClient, promocodeServiceClient, userServiceClient);
        sequence.verify(orderRepository).save(saved);
        sequence.verify(orderItemRepository).saveAll(any());
        sequence.verify(cartServiceClient).clearCart(USER_ID);
        sequence.verify(orderItemRepository).deleteAllByOrder_Id(saved.getId());
        sequence.verify(orderRepository).deleteById(saved.getId());
        sequence.verify(promocodeServiceClient).releasePromocode(any());
        sequence.verify(userServiceClient).restorePoints(any(), any());
    }

    private Order savedOrder() {
        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<OrderItem> savedItems() {
        ArgumentCaptor<List<OrderItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(orderItemRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private static CreateOrderRequest request(String promocode, boolean useBonus) {
        return new CreateOrderRequest(
                new CreateOrderRequest.Customer("Иван Петров", "+79001110001"),
                promocode,
                useBonus);
    }

    private static InternalGetUserCartResponse cart(int quantity, int hours) {
        return InternalGetUserCartResponse.builder()
                .cartId(CART_ID)
                .rentStartDate(LocalDate.of(2026, 12, 20))
                .rentDurationHours(hours)
                .pickupPointId(PICKUP_ID)
                .items(List.of(new InternalGetUserCartResponse.Item(MODEL_ID, quantity)))
                .build();
    }

    private static GetPickupPointResponse pickupPoint() {
        return new GetPickupPointResponse(PICKUP_ID, "Авиамоторная");
    }

    private static GetModelsInfoInternalResponse catalog(BigDecimal pricePerHour) {
        return GetModelsInfoInternalResponse.builder()
                .models(List.of(GetModelsInfoInternalResponse.ModelDto.builder()
                        .id(MODEL_ID)
                        .itemName("Fischer RC4 Race")
                        .pricePerHour(pricePerHour)
                        .categoryId(CATEGORY_ID)
                        .imageLink("https://s3.example/models/fischer.jpg")
                        .build()))
                .modelsNotFound(List.of())
                .build();
    }

    private static FeignException feign(int status, String message) {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "/downstream",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null);
        Response response = Response.builder()
                .status(status)
                .reason("error")
                .request(request)
                .body("{\"message\":\"" + message + "\"}", StandardCharsets.UTF_8)
                .build();
        return FeignException.errorStatus("downstream", response);
    }
}
