package ru.saschoolsport.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ru.saschoolsport.contracts.cart.GetCart;
import ru.saschoolsport.contracts.catalog.CheckModelAvailability;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;
import ru.saschoolsport.contracts.catalog.GetPickupPoint;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import ru.saschoolsport.contracts.user.SpendPoints;
import ru.saschoolsport.order.client.CartServiceClient;
import ru.saschoolsport.order.client.CatalogServiceClient;
import ru.saschoolsport.order.client.PromocodeServiceClient;
import ru.saschoolsport.order.client.UserServiceClient;
import ru.saschoolsport.order.dto.CreateOrder;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.exception.UnresolvedReferenceException;
import ru.saschoolsport.order.repository.OrderItemRepository;
import ru.saschoolsport.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderCreationService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartServiceClient cartServiceClient;
    private final CatalogServiceClient catalogServiceClient;
    private final PromocodeServiceClient promocodeServiceClient;
    private final UserServiceClient userServiceClient;
    private final TransactionTemplate transactionTemplate;
    private final OrderCompensationService compensationService;

    public CreateOrder.Response createOrder(CreateOrder.Request request, UUID userId) {
        PreparedOrder prepared = prepare(request, userId);
        UUID orderId = UUID.randomUUID();
        UsePromocode.Response promo = null;
        int usedPoints = 0;
        boolean saved = false;
        try {
            if (prepared.promocodeCode != null) {
                promo = OrderDownstream.call(() -> promocodeServiceClient.usePromocode(promocodeRequest(prepared, userId)));
            }
            BigDecimal discount = OrderPriceCalculator.discountAmount(
                    promo == null ? null : promo.discountAmount(), prepared.fixedTotal);
            int maxPoints = OrderPriceCalculator.wholeRubles(prepared.fixedTotal.subtract(discount));
            if (prepared.useBonus && maxPoints > 0) {
                SpendPoints.Response spent = OrderDownstream.call(() -> userServiceClient.spendPoints(
                        userId, new SpendPoints.Request(maxPoints, orderId)));
                usedPoints = spent == null || spent.usedPoints() == null ? 0 : spent.usedPoints();
            }
            Order order = newOrder(orderId, userId, request, prepared, promo, discount, usedPoints);
            List<OrderItem> items = orderItems(order, prepared.lines);
            transactionTemplate.executeWithoutResult(status -> {
                orderRepository.save(order);
                orderItemRepository.saveAll(items);
            });
            saved = true;
            OrderDownstream.call(() -> {
                cartServiceClient.clearCart(userId);
                return null;
            });
            return OrderMapper.toResponse(order);
        } catch (RuntimeException ex) {
            if (saved) {
                compensationService.deleteSavedOrder(orderId);
            }
            compensationService.compensate(userId, orderId, promo, usedPoints);
            throw OrderDownstream.translate(ex);
        }
    }

    private PreparedOrder prepare(CreateOrder.Request request, UUID userId) {
        GetCart.Response cart = OrderDownstream.call(() -> cartServiceClient.internalGetUserCart(userId));
        if (cart == null) {
            throw new UnresolvedReferenceException("Cart not found");
        }
        if (cart.items() == null || cart.items().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }
        if (cart.rentStartDate() == null) {
            throw new IllegalArgumentException("Rental start date is not set");
        }
        if (cart.rentDurationHours() == null || cart.rentDurationHours() <= 0) {
            throw new IllegalArgumentException("Rental duration is not set");
        }
        if (cart.pickupPointId() == null) {
            throw new IllegalArgumentException("Pickup point is not selected");
        }
        GetPickupPoint.Response pickupPoint = OrderDownstream.call(() ->
                catalogServiceClient.getPickupPointById(cart.pickupPointId()));
        if (pickupPoint == null || pickupPoint.id() == null) {
            throw new UnresolvedReferenceException("Pickup point not found");
        }

        Map<UUID, Integer> quantityByModel = new LinkedHashMap<>();
        for (GetCart.Response.Item item : cart.items()) {
            if (item.modelId() == null || item.quantity() == null || item.quantity() < 1) {
                throw new IllegalArgumentException("Cart item is invalid");
            }
            quantityByModel.merge(item.modelId(), item.quantity(), Integer::sum);
        }

        GetModelsInfo.Response catalog = OrderDownstream.call(() -> catalogServiceClient.getModelsInfo(
                new GetModelsInfo.Request(new ArrayList<>(quantityByModel.keySet()))));
        if (catalog == null || catalog.modelsNotFound() != null && !catalog.modelsNotFound().isEmpty()) {
            throw new UnresolvedReferenceException("Model not found");
        }
        Map<UUID, GetModelsInfo.Response.ModelDto> models = new LinkedHashMap<>();
        if (catalog.models() != null) {
            for (GetModelsInfo.Response.ModelDto model : catalog.models()) {
                if (model.id() != null) {
                    models.put(model.id(), model);
                }
            }
        }

        CheckModelAvailability.Response availability = OrderDownstream.call(() -> catalogServiceClient.checkModelAvailability(
                new CheckModelAvailability.Request(new ArrayList<>(quantityByModel.keySet()), cart.pickupPointId())));
        if (availability == null || availability.unavailable() == null || !availability.unavailable().isEmpty()) {
            throw new IllegalArgumentException(unavailableMessage(availability));
        }

        List<PricedLine> lines = new ArrayList<>();
        BigDecimal fixedTotal = BigDecimal.ZERO;
        BigDecimal hours = BigDecimal.valueOf(cart.rentDurationHours());
        for (Map.Entry<UUID, Integer> entry : quantityByModel.entrySet()) {
            GetModelsInfo.Response.ModelDto model = models.get(entry.getKey());
            if (model == null) {
                throw new UnresolvedReferenceException("Model not found");
            }
            BigDecimal lineAmount = OrderPriceCalculator.lineAmount(model.pricePerHour(), entry.getValue(), hours);
            lines.add(new PricedLine(entry.getKey(), entry.getValue(), lineAmount, model));
            fixedTotal = fixedTotal.add(lineAmount);
        }

        String code = request.promocode() == null ? null : request.promocode().trim();
        if (code != null && code.isEmpty()) {
            code = null;
        }
        return new PreparedOrder(
                cart,
                lines,
                fixedTotal.setScale(2, RoundingMode.HALF_UP),
                code,
                Boolean.TRUE.equals(request.useBonus()));
    }

    private UsePromocode.Request promocodeRequest(PreparedOrder prepared, UUID userId) {
        List<UsePromocode.Request.Line> lines = prepared.lines.stream()
                .map(line -> new UsePromocode.Request.Line(
                        line.modelId(),
                        line.modelId(),
                        line.model().categoryId(),
                        line.quantity(),
                        line.lineAmount()))
                .toList();
        return new UsePromocode.Request(prepared.promocodeCode, userId, lines);
    }

    private Order newOrder(
            UUID orderId,
            UUID userId,
            CreateOrder.Request request,
            PreparedOrder prepared,
            UsePromocode.Response promo,
            BigDecimal discount,
            int usedPoints) {
        BigDecimal amountToPay = OrderPriceCalculator.amountToPay(prepared.fixedTotal, discount, usedPoints);
        Order order = new Order();
        order.setId(orderId);
        order.setOrderNumber(nextOrderNumber());
        order.setUserId(userId);
        order.setCustomerName(request.customer().name().trim());
        order.setCustomerPhone(request.customer().phone().trim());
        order.setPickupPointId(prepared.cart().pickupPointId());
        order.setPromocodeId(promo == null ? null : promo.promocodeId());
        order.setPlannedRentStartDate(prepared.cart().rentStartDate());
        order.setPlannedRentalDurationHours(prepared.cart().rentDurationHours());
        order.setOrderStatus(OrderStatus.RESERVED);
        order.setFixedTotalPrice(prepared.fixedTotal);
        order.setDiscountAmount(discount);
        order.setUsedPoints(usedPoints);
        order.setAmountToPay(amountToPay);
        return order;
    }

    private static List<OrderItem> orderItems(Order order, List<PricedLine> lines) {
        List<OrderItem> items = new ArrayList<>();
        for (PricedLine line : lines) {
            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setCatalogModelId(line.modelId());
            item.setPlannedQuantity(line.quantity());
            Map<String, Object> include = new LinkedHashMap<>();
            include.put("itemName", line.model().itemName());
            include.put("pricePerHour", line.model().pricePerHour());
            include.put("imageLink", line.model().imageLink());
            item.setItemInclude(include);
            items.add(item);
        }
        return items;
    }

    private static String unavailableMessage(CheckModelAvailability.Response availability) {
        if (availability == null || availability.unavailable() == null || availability.unavailable().isEmpty()) {
            return "Model is not available at the pickup point";
        }
        return availability.unavailable().stream()
                .map(item -> item.modelId() + ": " + item.message())
                .collect(Collectors.joining("; "));
    }

    private record PreparedOrder(
            GetCart.Response cart,
            List<PricedLine> lines,
            BigDecimal fixedTotal,
            String promocodeCode,
            boolean useBonus) {
    }

    private record PricedLine(
            UUID modelId,
            int quantity,
            BigDecimal lineAmount,
            GetModelsInfo.Response.ModelDto model) {
    }

    private String nextOrderNumber() {
        return "P-" + String.format("%05d", orderRepository.nextOrderNumber());
    }
}
