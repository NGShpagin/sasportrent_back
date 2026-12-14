package ru.saschoolsport.order.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.contracts.promocode.ReleasePromocode;
import ru.saschoolsport.contracts.user.RestorePoints;
import ru.saschoolsport.order.client.PromocodeServiceClient;
import ru.saschoolsport.order.client.UserServiceClient;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.exception.ForbiddenException;
import ru.saschoolsport.order.repository.OrderRepository;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderCancellationService {

    private final OrderRepository orderRepository;
    private final PromocodeServiceClient promocodeServiceClient;
    private final UserServiceClient userServiceClient;

    @Transactional
    public void cancelOrder(UUID orderId, UUID userId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        if (!userId.equals(order.getUserId())) {
            throw new ForbiddenException("Order belongs to another user");
        }
        if (!OrderStatusPolicy.canCancel(order.getOrderStatus())) {
            return;
        }
        if (order.getPromocodeId() != null) {
            OrderDownstream.call(() -> {
                promocodeServiceClient.releasePromocode(
                        new ReleasePromocode.Request(order.getPromocodeId(), userId));
                return null;
            });
        }
        int usedPoints = order.getUsedPoints() == null ? 0 : order.getUsedPoints();
        if (usedPoints > 0) {
            OrderDownstream.call(() -> {
                userServiceClient.restorePoints(userId, new RestorePoints.Request(usedPoints, orderId));
                return null;
            });
        }
        order.setOrderStatus(OrderStatus.CANCELLED);
    }
}
