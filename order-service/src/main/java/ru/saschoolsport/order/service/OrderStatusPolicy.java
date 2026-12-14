package ru.saschoolsport.order.service;

import jakarta.persistence.EntityExistsException;
import ru.saschoolsport.order.entity.OrderStatus;

final class OrderStatusPolicy {

    private OrderStatusPolicy() {
    }

    static void requireIssuable(OrderStatus status) {
        if (status == OrderStatus.ISSUED) {
            throw new EntityExistsException("Order already issued");
        }
        if (status != OrderStatus.RESERVED) {
            throw new EntityExistsException("Only a reserved order can be issued");
        }
    }

    static void requireReturnable(OrderStatus status) {
        if (status == OrderStatus.RETURNED) {
            throw new EntityExistsException("Order already returned");
        }
        if (status != OrderStatus.ISSUED) {
            throw new EntityExistsException("Only an issued order can be returned");
        }
    }

    static boolean canCancel(OrderStatus status) {
        if (status == OrderStatus.CANCELLED) {
            return false;
        }
        if (status != OrderStatus.RESERVED) {
            throw new EntityExistsException("Only a reserved order can be cancelled");
        }
        return true;
    }
}
