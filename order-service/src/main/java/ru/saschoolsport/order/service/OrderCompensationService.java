package ru.saschoolsport.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ru.saschoolsport.contracts.promocode.ReleasePromocode;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import ru.saschoolsport.contracts.user.RestorePoints;
import ru.saschoolsport.order.client.PromocodeServiceClient;
import ru.saschoolsport.order.client.UserServiceClient;
import ru.saschoolsport.order.repository.OrderItemRepository;
import ru.saschoolsport.order.repository.OrderRepository;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCompensationService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PromocodeServiceClient promocodeServiceClient;
    private final UserServiceClient userServiceClient;
    private final TransactionTemplate transactionTemplate;

    void deleteSavedOrder(UUID orderId) {
        try {
            transactionTemplate.executeWithoutResult(status -> {
                orderItemRepository.deleteAllByOrder_Id(orderId);
                orderRepository.deleteById(orderId);
            });
        } catch (RuntimeException ex) {
            log.error("Failed to remove order {} after the cart could not be cleared", orderId, ex);
        }
    }

    void compensate(UUID userId, UUID orderId, UsePromocode.Response promo, int usedPoints) {
        if (promo != null && promo.promocodeId() != null) {
            try {
                promocodeServiceClient.releasePromocode(new ReleasePromocode.Request(promo.promocodeId(), userId));
            } catch (RuntimeException ex) {
                log.error("Failed to release promocode {} for user {}", promo.promocodeId(), userId, ex);
            }
        }
        if (usedPoints > 0) {
            try {
                userServiceClient.restorePoints(userId, new RestorePoints.Request(usedPoints, orderId));
            } catch (RuntimeException ex) {
                log.error("Failed to restore {} points for user {}", usedPoints, userId, ex);
            }
        }
    }
}
