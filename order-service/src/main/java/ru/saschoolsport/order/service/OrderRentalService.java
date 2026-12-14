package ru.saschoolsport.order.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.contracts.authz.PermissionCheck;
import ru.saschoolsport.contracts.user.AccruePoints;
import ru.saschoolsport.order.client.AuthzServiceClient;
import ru.saschoolsport.order.client.UserServiceClient;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.exception.ForbiddenException;
import ru.saschoolsport.order.repository.OrderItemRepository;
import ru.saschoolsport.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderRentalService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserServiceClient userServiceClient;
    private final AuthzServiceClient authzServiceClient;

    private static final String ISSUE_ORDER = "order-service.orders.issue";
    private static final String RETURN_ORDER = "order-service.orders.return";

    @Transactional
    public void issueOrder(UUID orderId, UUID userId) {
        requireStaff(userId, ISSUE_ORDER, "Only staff can issue an order");
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        OrderStatusPolicy.requireIssuable(order.getOrderStatus());
        List<OrderItem> items = orderItemRepository.findAllByOrder_Id(orderId);
        for (OrderItem item : items) {
            item.setIssuedQuantity(item.getPlannedQuantity());
        }
        order.setActualIssuedAt(Instant.now());
        order.setIssuedByEmployeeId(userId);
        order.setOrderStatus(OrderStatus.ISSUED);
    }

    @Transactional
    public void completeOrder(UUID orderId, UUID userId) {
        requireStaff(userId, RETURN_ORDER, "Only staff can return an order");
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        OrderStatusPolicy.requireReturnable(order.getOrderStatus());
        if (order.getActualIssuedAt() == null) {
            throw new IllegalArgumentException("Rental start time is not set");
        }
        Instant actualEnd = Instant.now();
        List<OrderItem> items = orderItemRepository.findAllByOrder_Id(orderId);
        BigDecimal added = OvertimeCalculator.overtimeCharge(order, items, actualEnd);
        BigDecimal payable = Objects.requireNonNullElse(order.getAmountToPay(), BigDecimal.ZERO)
                .add(added).setScale(2, RoundingMode.HALF_UP);
        AccruePoints.Response accrued = OrderDownstream.call(() -> userServiceClient.accruePoints(
                order.getUserId(), new AccruePoints.Request(payable, orderId)));
        for (OrderItem item : items) {
            int issued = item.getIssuedQuantity() == null ? item.getPlannedQuantity() : item.getIssuedQuantity();
            item.setReturnedQuantity(issued);
        }
        order.setAddedPrice(added);
        order.setAccruedPoints(accrued == null || accrued.accruedPoints() == null ? 0 : accrued.accruedPoints());
        order.setActualEndAt(actualEnd);
        order.setReturnedByEmployeeId(userId);
        order.setOrderStatus(OrderStatus.RETURNED);
    }

    private void requireStaff(UUID userId, String permission, String message) {
        PermissionCheck.Response check = authzServiceClient.hasPermission(userId, permission);
        if (check == null || !check.hasPermission()) {
            throw new ForbiddenException(message);
        }
    }
}
