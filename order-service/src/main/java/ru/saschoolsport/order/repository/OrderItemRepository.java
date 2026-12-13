package ru.saschoolsport.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderItemId;

import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, OrderItemId> {

    List<OrderItem> findAllByOrder_Id(UUID orderId);

    List<OrderItem> findAllByOrder_IdIn(List<UUID> orderIds);

    void deleteAllByOrder_Id(UUID orderId);
}
