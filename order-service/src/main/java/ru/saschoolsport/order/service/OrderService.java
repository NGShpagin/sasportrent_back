package ru.saschoolsport.order.service;

import feign.FeignException;
import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import ru.saschoolsport.order.client.AuthzServiceClient;
import ru.saschoolsport.order.exception.ForbiddenException;
import ru.saschoolsport.order.exception.UnresolvedReferenceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ru.saschoolsport.order.client.CartServiceClient;
import ru.saschoolsport.order.client.CatalogServiceClient;
import ru.saschoolsport.order.client.PromocodeServiceClient;
import ru.saschoolsport.order.client.UserServiceClient;
import ru.saschoolsport.order.dto.*;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.repository.OrderRepository;
import ru.saschoolsport.order.repository.OrderItemRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "createdAt", "updatedAt"
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartServiceClient cartServiceClient;
    private final CatalogServiceClient catalogServiceClient;
    private final PromocodeServiceClient promocodeServiceClient;
    private final UserServiceClient userServiceClient;
    private final AuthzServiceClient authzServiceClient;
    private final TransactionTemplate transactionTemplate;

    private static final String READ_ANY_ORDER = "order-service.orders.read";
    private static final String ISSUE_ORDER = "order-service.orders.issue";
    private static final String RETURN_ORDER = "order-service.orders.return";

    @Transactional(readOnly = true)
    public GetOrdersResponse getOrders(int page, int size, String sortBy, String sortDir) {
        return toListResponse(orderRepository.findAll(pageable(page, size, sortBy, sortDir)));
    }

    @Transactional(readOnly = true)
    public GetOrdersResponse getMyOrders(UUID userId, int page, int size, String sortBy, String sortDir,
                                         List<OrderStatus> statuses) {
        Pageable pageable = pageable(page, size, sortBy, sortDir);
        if (statuses == null || statuses.isEmpty()) {
            return toListResponse(orderRepository.findAllByUserId(userId, pageable));
        }
        return toListResponse(orderRepository.findAllByUserIdAndOrderStatusIn(userId, statuses, pageable));
    }

    @Transactional
    public void issueOrder(UUID orderId, UUID userId) {
        requireStaff(userId, ISSUE_ORDER, "Only staff can issue an order");
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        if (order.getOrderStatus() == OrderStatus.ISSUED) {
            throw new EntityExistsException("Order already issued");
        }
        if (order.getOrderStatus() != OrderStatus.RESERVED) {
            throw new EntityExistsException("Only a reserved order can be issued");
        }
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
        if (order.getOrderStatus() == OrderStatus.RETURNED) {
            throw new EntityExistsException("Order already returned");
        }
        if (order.getOrderStatus() != OrderStatus.ISSUED) {
            throw new EntityExistsException("Only an issued order can be returned");
        }
        if (order.getActualIssuedAt() == null) {
            throw new IllegalArgumentException("Rental start time is not set");
        }
        Instant actualEnd = Instant.now();
        List<OrderItem> items = orderItemRepository.findAllByOrder_Id(orderId);
        BigDecimal added = overtimeCharge(order, items, actualEnd);
        BigDecimal payable = safeBigDecimal(order.getAmountToPay()).add(added).setScale(2, RoundingMode.HALF_UP);
        AccruePointsResponse accrued = call(() -> userServiceClient.accruePoints(
                order.getUserId(), new AccruePointsRequest(payable, orderId)));
        for (OrderItem item : items) {
            int issued = item.getIssuedQuantity() == null ? item.getPlannedQuantity() : item.getIssuedQuantity();
            item.setReturnedQuantity(issued);
        }
        order.setAddedPrice(added);
        order.setAccruedPoints(accrued == null || accrued.getAccruedPoints() == null ? 0 : accrued.getAccruedPoints());
        order.setActualEndAt(actualEnd);
        order.setReturnedByEmployeeId(userId);
        order.setOrderStatus(OrderStatus.RETURNED);
    }

    @Transactional
    public void cancelOrder(UUID orderId, UUID userId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        if (!userId.equals(order.getUserId())) {
            throw new ForbiddenException("Order belongs to another user");
        }
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            return;
        }
        if (order.getOrderStatus() != OrderStatus.RESERVED) {
            throw new EntityExistsException("Only a reserved order can be cancelled");
        }
        if (order.getPromocodeId() != null) {
            call(() -> {
                promocodeServiceClient.releasePromocode(
                        new ReleasePromocodeRequest(order.getPromocodeId(), userId));
                return null;
            });
        }
        int usedPoints = order.getUsedPoints() == null ? 0 : order.getUsedPoints();
        if (usedPoints > 0) {
            call(() -> {
                userServiceClient.restorePoints(userId, new RestorePointsRequest(usedPoints, orderId));
                return null;
            });
        }
        order.setOrderStatus(OrderStatus.CANCELLED);
    }

    public CreateOrderResponse createOrder(CreateOrderRequest request, UUID userId) {
        PreparedOrder prepared = prepare(request, userId);
        UUID orderId = UUID.randomUUID();
        UsePromocodeResponse promo = null;
        int usedPoints = 0;
        boolean saved = false;
        try {
            if (prepared.promocodeCode != null) {
                promo = call(() -> promocodeServiceClient.usePromocode(promocodeRequest(prepared, userId)));
            }
            BigDecimal discount = discountAmount(promo, prepared.fixedTotal);
            int maxPoints = wholeRubles(prepared.fixedTotal.subtract(discount));
            if (prepared.useBonus && maxPoints > 0) {
                SpendPointsResponse spent = call(() -> userServiceClient.spendPoints(
                        userId, new SpendPointsRequest(maxPoints, orderId)));
                usedPoints = spent == null || spent.getUsedPoints() == null ? 0 : spent.getUsedPoints();
            }
            Order order = newOrder(orderId, userId, request, prepared, promo, discount, usedPoints);
            List<OrderItem> items = orderItems(order, prepared.lines);
            transactionTemplate.executeWithoutResult(status -> {
                orderRepository.save(order);
                orderItemRepository.saveAll(items);
            });
            saved = true;
            call(() -> {
                cartServiceClient.clearCart(userId);
                return null;
            });
            return toResponse(order);
        } catch (RuntimeException ex) {
            if (saved) {
                deleteSavedOrder(orderId);
            }
            compensate(userId, orderId, promo, usedPoints);
            throw translate(ex);
        }
    }

    private PreparedOrder prepare(CreateOrderRequest request, UUID userId) {
        InternalGetUserCartResponse cart = call(() -> cartServiceClient.internalGetUserCart(userId));
        if (cart == null) {
            throw new UnresolvedReferenceException("Cart not found");
        }
        if (cart.getItems() == null || cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }
        if (cart.getRentStartDate() == null) {
            throw new IllegalArgumentException("Rental start date is not set");
        }
        if (cart.getRentDurationHours() == null || cart.getRentDurationHours() <= 0) {
            throw new IllegalArgumentException("Rental duration is not set");
        }
        if (cart.getPickupPointId() == null) {
            throw new IllegalArgumentException("Pickup point is not selected");
        }
        GetPickupPointResponse pickupPoint = call(() ->
                catalogServiceClient.getPickupPointById(cart.getPickupPointId()));
        if (pickupPoint == null || pickupPoint.getId() == null) {
            throw new UnresolvedReferenceException("Pickup point not found");
        }

        Map<UUID, Integer> quantityByModel = new LinkedHashMap<>();
        for (InternalGetUserCartResponse.Item item : cart.getItems()) {
            if (item.getModelId() == null || item.getQuantity() == null || item.getQuantity() < 1) {
                throw new IllegalArgumentException("Cart item is invalid");
            }
            quantityByModel.merge(item.getModelId(), item.getQuantity(), Integer::sum);
        }

        GetModelsInfoInternalResponse catalog = call(() -> catalogServiceClient.getModelsInfo(
                new GetModelsInfoInternalRequest(new ArrayList<>(quantityByModel.keySet()))));
        if (catalog == null || catalog.getModelsNotFound() != null && !catalog.getModelsNotFound().isEmpty()) {
            throw new UnresolvedReferenceException("Model not found");
        }
        Map<UUID, GetModelsInfoInternalResponse.ModelDto> models = new LinkedHashMap<>();
        if (catalog.getModels() != null) {
            for (GetModelsInfoInternalResponse.ModelDto model : catalog.getModels()) {
                if (model.getId() != null) {
                    models.put(model.getId(), model);
                }
            }
        }

        CheckModelAvailabilityResponse availability = call(() -> catalogServiceClient.checkModelAvailability(
                new CheckModelAvailabilityRequest(new ArrayList<>(quantityByModel.keySet()), cart.getPickupPointId())));
        if (availability == null || availability.getUnavailable() == null || !availability.getUnavailable().isEmpty()) {
            throw new IllegalArgumentException(unavailableMessage(availability));
        }

        List<PricedLine> lines = new ArrayList<>();
        BigDecimal fixedTotal = BigDecimal.ZERO;
        BigDecimal hours = BigDecimal.valueOf(cart.getRentDurationHours());
        for (Map.Entry<UUID, Integer> entry : quantityByModel.entrySet()) {
            GetModelsInfoInternalResponse.ModelDto model = models.get(entry.getKey());
            if (model == null) {
                throw new UnresolvedReferenceException("Model not found");
            }
            if (model.getPricePerHour() == null) {
                throw new IllegalArgumentException("Model price is not set");
            }
            BigDecimal lineAmount = model.getPricePerHour()
                    .multiply(BigDecimal.valueOf(entry.getValue()))
                    .multiply(hours)
                    .setScale(2, RoundingMode.HALF_UP);
            lines.add(new PricedLine(entry.getKey(), entry.getValue(), lineAmount, model));
            fixedTotal = fixedTotal.add(lineAmount);
        }

        String code = request.getPromocode() == null ? null : request.getPromocode().trim();
        if (code != null && code.isEmpty()) {
            code = null;
        }
        return new PreparedOrder(
                cart,
                lines,
                fixedTotal.setScale(2, RoundingMode.HALF_UP),
                code,
                Boolean.TRUE.equals(request.getUseBonus()));
    }

    private UsePromocodeRequest promocodeRequest(PreparedOrder prepared, UUID userId) {
        List<UsePromocodeRequest.Line> lines = prepared.lines.stream()
                .map(line -> new UsePromocodeRequest.Line(
                        line.modelId(),
                        line.modelId(),
                        line.model().getCategoryId(),
                        line.quantity(),
                        line.lineAmount()))
                .toList();
        return new UsePromocodeRequest(prepared.promocodeCode, userId, lines);
    }

    private static BigDecimal discountAmount(UsePromocodeResponse promo, BigDecimal fixedTotal) {
        if (promo == null || promo.getDiscountAmount() == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal discount = promo.getDiscountAmount().setScale(2, RoundingMode.HALF_UP);
        if (discount.signum() < 0 || discount.compareTo(fixedTotal) > 0) {
            throw new IllegalArgumentException("Promocode discount is invalid");
        }
        return discount;
    }

    private static int wholeRubles(BigDecimal amount) {
        if (amount.signum() <= 0) {
            return 0;
        }
        return amount.setScale(0, RoundingMode.DOWN).intValueExact();
    }

    private Order newOrder(
            UUID orderId,
            UUID userId,
            CreateOrderRequest request,
            PreparedOrder prepared,
            UsePromocodeResponse promo,
            BigDecimal discount,
            int usedPoints) {
        if (usedPoints < 0) {
            throw new IllegalArgumentException("Used points are invalid");
        }
        BigDecimal amountToPay = prepared.fixedTotal
                .subtract(discount)
                .subtract(BigDecimal.valueOf(usedPoints))
                .setScale(2, RoundingMode.HALF_UP);
        if (amountToPay.signum() < 0) {
            throw new IllegalArgumentException("Amount to pay is negative");
        }
        Order order = new Order();
        order.setId(orderId);
        order.setOrderNumber(nextOrderNumber());
        order.setUserId(userId);
        order.setCustomerName(request.getCustomer().getName().trim());
        order.setCustomerPhone(request.getCustomer().getPhone().trim());
        order.setPickupPointId(prepared.cart().getPickupPointId());
        order.setPromocodeId(promo == null ? null : promo.getPromocodeId());
        order.setPlannedRentStartDate(prepared.cart().getRentStartDate());
        order.setPlannedRentalDurationHours(prepared.cart().getRentDurationHours());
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
            include.put("itemName", line.model().getItemName());
            include.put("pricePerHour", line.model().getPricePerHour());
            include.put("imageLink", line.model().getImageLink());
            item.setItemInclude(include);
            items.add(item);
        }
        return items;
    }

    private static CreateOrderResponse toResponse(Order order) {
        return new CreateOrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getOrderStatus(),
                order.getFixedTotalPrice(),
                order.getDiscountAmount(),
                order.getUsedPoints(),
                order.getAmountToPay(),
                order.getPromocodeId());
    }

    private void deleteSavedOrder(UUID orderId) {
        try {
            transactionTemplate.executeWithoutResult(status -> {
                orderItemRepository.deleteAllByOrder_Id(orderId);
                orderRepository.deleteById(orderId);
            });
        } catch (RuntimeException ex) {
            log.error("Failed to remove order {} after the cart could not be cleared", orderId, ex);
        }
    }

    private void compensate(UUID userId, UUID orderId, UsePromocodeResponse promo, int usedPoints) {
        if (promo != null && promo.getPromocodeId() != null) {
            try {
                promocodeServiceClient.releasePromocode(new ReleasePromocodeRequest(promo.getPromocodeId(), userId));
            } catch (RuntimeException ex) {
                log.error("Failed to release promocode {} for user {}", promo.getPromocodeId(), userId, ex);
            }
        }
        if (usedPoints > 0) {
            try {
                userServiceClient.restorePoints(userId, new RestorePointsRequest(usedPoints, orderId));
            } catch (RuntimeException ex) {
                log.error("Failed to restore {} points for user {}", usedPoints, userId, ex);
            }
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof FeignException feign) {
            return translateFeign(feign);
        }
        return ex;
    }

    private static RuntimeException translateFeign(FeignException ex) {
        String message = downstreamMessage(ex);
        if (ex.status() == 404) {
            return new UnresolvedReferenceException(message);
        }
        if (ex.status() == 409) {
            if (isUnresolvedReference(ex)) {
                return new UnresolvedReferenceException(message);
            }
            return new EntityExistsException(message);
        }
        if (ex.status() >= 400 && ex.status() < 500) {
            return new IllegalArgumentException(message);
        }
        return ex;
    }

    private static String unavailableMessage(CheckModelAvailabilityResponse availability) {
        if (availability == null || availability.getUnavailable() == null || availability.getUnavailable().isEmpty()) {
            return "Model is not available at the pickup point";
        }
        return availability.getUnavailable().stream()
                .map(item -> item.getModelId() + ": " + item.getMessage())
                .collect(Collectors.joining("; "));
    }

    private static boolean isUnresolvedReference(FeignException ex) {
        String body = ex.contentUTF8();
        return body != null && body.contains("\"Unresolved reference\"");
    }

    private static String downstreamMessage(FeignException ex) {
        String body = ex.contentUTF8();
        if (body == null || body.isBlank()) {
            return "Downstream service rejected the request";
        }
        int key = body.indexOf("\"message\"");
        if (key >= 0) {
            int colon = body.indexOf(':', key);
            int start = colon < 0 ? -1 : body.indexOf('"', colon + 1);
            int end = start < 0 ? -1 : body.indexOf('"', start + 1);
            if (start >= 0 && end > start) {
                return body.substring(start + 1, end);
            }
        }
        return body;
    }

    private static <T> T call(java.util.function.Supplier<T> call) {
        try {
            return call.get();
        } catch (FeignException ex) {
            throw translateFeign(ex);
        }
    }

    private record PreparedOrder(
            InternalGetUserCartResponse cart,
            List<PricedLine> lines,
            BigDecimal fixedTotal,
            String promocodeCode,
            boolean useBonus) {
    }

    private record PricedLine(
            UUID modelId,
            int quantity,
            BigDecimal lineAmount,
            GetModelsInfoInternalResponse.ModelDto model) {
    }

    private String nextOrderNumber() {
        return "P-" + String.format("%05d", orderRepository.nextOrderNumber());
    }

    private GetOrdersResponse toListResponse(Page<Order> page) {
        List<UUID> ids = page.getContent().stream().map(order -> order.getId()).toList();
        List<OrderItem> orderItems = ids.isEmpty() ? List.of() : orderItemRepository.findAllByOrder_IdIn(ids);
        Map<UUID, String> imageLinks = imageLinksFor(orderItems);
        Map<UUID, List<GetOrderByIdResponse.OrderItemDto>> items = orderItems.stream()
                .collect(Collectors.groupingBy(
                        item -> item.getOrder().getId(),
                        Collectors.mapping(
                                item -> toItemDto(item, imageLinks.get(item.getCatalogModelId())),
                                Collectors.toList())));
        return GetOrdersResponse.from(page, items);
    }

    private GetOrderByIdResponse.OrderItemDto toItemDto(OrderItem item, String imageLink) {
        CatalogItemDto include = toCatalogItem(item.getItemInclude());
        if (include.getImageLink() == null) {
            include.setImageLink(imageLink);
        }
        return GetOrderByIdResponse.OrderItemDto.builder()
                .catalogModelItemId(item.getCatalogModelId())
                .plannedQuantity(item.getPlannedQuantity())
                .issuedQuantity(item.getIssuedQuantity() == null ? 0 : item.getIssuedQuantity())
                .returnedQuantity(item.getReturnedQuantity() == null ? 0 : item.getReturnedQuantity())
                .itemInclude(include)
                .build();
    }

    private Map<UUID, String> imageLinksFor(List<OrderItem> items) {
        List<UUID> missing = new ArrayList<>();
        for (OrderItem item : items) {
            if (item.getCatalogModelId() == null || hasStoredImageLink(item.getItemInclude())) {
                continue;
            }
            if (!missing.contains(item.getCatalogModelId())) {
                missing.add(item.getCatalogModelId());
            }
        }
        if (missing.isEmpty()) {
            return Map.of();
        }
        try {
            GetModelsInfoInternalResponse catalog = catalogServiceClient.getModelsInfo(
                    new GetModelsInfoInternalRequest(missing));
            if (catalog == null || catalog.getModels() == null) {
                return Map.of();
            }
            Map<UUID, String> links = new LinkedHashMap<>();
            for (GetModelsInfoInternalResponse.ModelDto model : catalog.getModels()) {
                if (model.getId() != null && model.getImageLink() != null && !model.getImageLink().isBlank()) {
                    links.put(model.getId(), model.getImageLink());
                }
            }
            return links;
        } catch (RuntimeException ex) {
            log.warn("Could not load model photos for an order: {}", ex.getMessage());
            return Map.of();
        }
    }

    @Transactional(readOnly = true)
    public GetOrderByIdResponse getOrderById(UUID orderId, UUID userId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        if (!userId.equals(order.getUserId()) && !canReadAnyOrder(userId)) {
            throw new ForbiddenException("Order belongs to another user");
        }
        List<OrderItem> orderItems = orderItemRepository.findAllByOrder_Id(orderId);
        Map<UUID, String> imageLinks = imageLinksFor(orderItems);
        List<GetOrderByIdResponse.OrderItemDto> items = orderItems.stream()
                .map(item -> toItemDto(item, imageLinks.get(item.getCatalogModelId())))
                .toList();

        return GetOrderByIdResponse.builder()
                .orderId(order.getOrderNumber())
                .userId(order.getUserId())
                .customerName(order.getCustomerName())
                .customerPhone(order.getCustomerPhone())
                .pickupPointId(order.getPickupPointId())
                .orderStatus(order.getOrderStatus())
                .plannedRentStartDate(order.getPlannedRentStartDate())
                .plannedRentalDurationHours(order.getPlannedRentalDurationHours())
                .actualIssuedAt(order.getActualIssuedAt())
                .issuedByEmployeeId(order.getIssuedByEmployeeId())
                .fixedTotalPrice(order.getFixedTotalPrice())
                .discountAmount(safeBigDecimal(order.getDiscountAmount()))
                .usedPoints(order.getUsedPoints() == null ? 0 : order.getUsedPoints())
                .amountToPay(safeBigDecimal(order.getAmountToPay()))
                .accruedPoints(order.getAccruedPoints() == null ? 0 : order.getAccruedPoints())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .items(items)
                .build();
    }

    private static BigDecimal overtimeCharge(Order order, List<OrderItem> items, Instant actualEnd) {
        if (order.getPlannedRentalDurationHours() == null || order.getPlannedRentalDurationHours() <= 0) {
            throw new IllegalArgumentException("Rental duration is not set");
        }
        long extraHours = billedHours(order.getActualIssuedAt(), actualEnd) - order.getPlannedRentalDurationHours();
        if (extraHours <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal hours = BigDecimal.valueOf(extraHours);
        BigDecimal added = BigDecimal.ZERO;
        for (OrderItem item : items) {
            BigDecimal price = decimalValue(item.getItemInclude() == null ? Map.of() : item.getItemInclude());
            if (price == null) {
                throw new IllegalArgumentException("Model price is not set");
            }
            int quantity = item.getIssuedQuantity() != null ? item.getIssuedQuantity() : item.getPlannedQuantity();
            added = added.add(price.multiply(BigDecimal.valueOf(quantity)).multiply(hours));
        }
        return added.setScale(2, RoundingMode.HALF_UP);
    }

    private static long billedHours(Instant start, Instant end) {
        long seconds = Duration.between(start, end).getSeconds();
        if (seconds <= 0) {
            return 0;
        }
        return (seconds + 3599) / 3600;
    }

    private void requireStaff(UUID userId, String permission, String message) {
        PermissionCheckResponse check = authzServiceClient.hasPermission(userId, permission);
        if (check == null || !check.isHasPermission()) {
            throw new ForbiddenException(message);
        }
    }

    private boolean canReadAnyOrder(UUID userId) {
        PermissionCheckResponse check = authzServiceClient.hasPermission(userId, READ_ANY_ORDER);
        return check != null && check.isHasPermission();
    }

    private static CatalogItemDto toCatalogItem(Map<String, Object> include) {
        if (include == null || include.isEmpty()) {
            return new CatalogItemDto(null, null, null);
        }
        return new CatalogItemDto(
                textValue(include),
                decimalValue(include),
                imageLinkValue(include));
    }

    private static boolean hasStoredImageLink(Map<String, Object> include) {
        return include != null && (include.containsKey("imageLink") || include.containsKey("image_link"));
    }

    private static String imageLinkValue(Map<String, Object> include) {
        if (include == null) {
            return null;
        }
        for (String key : new String[]{"imageLink", "image_link"}) {
            Object value = include.get(key);
            if (value != null && !value.toString().isBlank()) {
                return value.toString();
            }
        }
        return null;
    }

    private static String textValue(Map<String, Object> include) {
        for (String key : new String[]{"itemName", "item_name"}) {
            Object value = include.get(key);
            if (value != null) {
                return value.toString();
            }
        }
        return null;
    }

    private static BigDecimal decimalValue(Map<String, Object> include) {
        for (String key : new String[]{"pricePerHour", "price_per_hour"}) {
            Object value = include.get(key);
            if (value instanceof BigDecimal decimal) {
                return decimal;
            }
            if (value instanceof Number number) {
                return new BigDecimal(number.toString());
            }
            if (value instanceof String text && !text.isBlank()) {
                return new BigDecimal(text);
            }
        }
        return null;
    }

    private static BigDecimal safeBigDecimal(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private Pageable pageable(int page, int size, String sortBy, String sortDir) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        Sort.Direction direction = Sort.Direction.fromOptionalString(sortDir)
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));
        return PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(sortBy)));
    }

    private String resolveSortProperty(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "updatedAt";
        }
        if (ALLOWED_SORT_PROPERTIES.contains(sortBy)) {
            return sortBy;
        }
        String camelCase = toCamelCase(sortBy);
        if (ALLOWED_SORT_PROPERTIES.contains(camelCase)) {
            return camelCase;
        }
        throw new IllegalArgumentException(
                "Invalid sort property: " + sortBy + ". Allowed: " + ALLOWED_SORT_PROPERTIES);
    }

    private static String toCamelCase(String snakeCase) {
        if (!snakeCase.contains("_")) {
            return snakeCase;
        }
        StringBuilder result = new StringBuilder();
        boolean upperNext = false;
        for (char ch : snakeCase.toCharArray()) {
            if (ch == '_') {
                upperNext = true;
            } else if (upperNext) {
                result.append(Character.toUpperCase(ch));
                upperNext = false;
            } else {
                result.append(ch);
            }
        }
        return result.toString();
    }

    private Sort sanitizeSort(Sort sort) {
        if (sort.isUnsorted()) {
            return Sort.by(Sort.Direction.ASC, "updatedAt");
        }
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_PROPERTIES.contains(order.getProperty())) {
                throw new IllegalArgumentException(
                        "Invalid sort property: " + order.getProperty()
                                + ". Allowed: " + ALLOWED_SORT_PROPERTIES);
            }
        }
        return sort;
    }
}
