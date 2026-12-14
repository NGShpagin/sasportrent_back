package ru.saschoolsport.cart.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.saschoolsport.cart.entity.CartItem;

import java.util.List;
import java.util.UUID;

public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

    @Query("""
            select item from CartItem item
            where item.cart.id = :cartId
            order by item.addedAt asc, item.id asc
            """)
    List<CartItem> findAllByCartId(@Param("cartId") UUID cartId);

    void deleteAllByCart_Id(UUID cartId);

    @Modifying
    @Query(value = """
            INSERT INTO cart_items (id, cart_id, equipment_id, quantity, added_at)
            VALUES (gen_random_uuid(), :cartId, :equipmentId, 1, now())
            ON CONFLICT (cart_id, equipment_id)
            DO UPDATE SET quantity = cart_items.quantity + 1
            """, nativeQuery = true)
    void addOrIncrement(@Param("cartId") UUID cartId, @Param("equipmentId") UUID equipmentId);
}
