package ru.saschoolsport.order.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderQueryService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "createdAt", "updatedAt"
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CatalogServiceClient catalogServiceClient;
    private final AuthzServiceClient authzServiceClient;

    private static final String READ_ANY_ORDER = "order-service.orders.read";

    @Transactional(readOnly = true)
    public GetOrderNumbers.Response getOrderNumbers(GetOrderNumbers.Request request) {
        var numbers = orderRepository.findByUserIdAndIdIn(request.userId(), request.orderIds()).stream()
                .collect(Collectors.toMap(OrderRepository.OrderNumber::id, OrderRepository.OrderNumber::orderNumber));
        return new GetOrderNumbers.Response(numbers);
    }

    @Transactional(readOnly = true)
    public GetOrders.Response getOrders(GetOrders.Request request) {
        Pageable pageable = pageable(request);
        if (request.search() == null || request.search().isBlank()) {
            return toListResponse(orderRepository.findAll(pageable));
        }
        // Legacy numbers use a lowercase hex suffix. Keep the indexed column unmodified.
        String number = request.search().strip().toUpperCase(Locale.ROOT);
        Set<String> numbers = new LinkedHashSet<>();
        numbers.add(number);
        if (number.startsWith("P-")) {
            numbers.add("P-" + number.substring(2).toLowerCase(Locale.ROOT));
        }
        return toListResponse(orderRepository.findByOrderNumberIn(numbers, pageable));
    }

    @Transactional(readOnly = true)
    public GetOrders.Response getMyOrders(UUID userId, GetOrders.Request request, List<OrderStatus> statuses) {
        Pageable pageable = pageable(request);
        if (statuses == null || statuses.isEmpty()) {
            return toListResponse(orderRepository.findAllByUserId(userId, pageable));
        }
        return toListResponse(orderRepository.findAllByUserIdAndOrderStatusIn(userId, statuses, pageable));
    }

    private GetOrders.Response toListResponse(Page<Order> page) {
        List<UUID> ids = page.getContent().stream().map(order -> order.getId()).toList();
        List<OrderItem> orderItems = ids.isEmpty() ? List.of() : orderItemRepository.findAllByOrder_IdIn(ids);
        Map<UUID, String> imageLinks = imageLinksFor(orderItems);
        Map<UUID, List<GetOrderById.Response.OrderItemDto>> items = orderItems.stream()
                .collect(Collectors.groupingBy(
                        item -> item.getOrder().getId(),
                        Collectors.mapping(
                                item -> OrderMapper.toItemDto(item, imageLinks.get(item.getCatalogModelId())),
                                Collectors.toList())));
        return GetOrders.Response.from(page, items);
    }

    private Map<UUID, String> imageLinksFor(List<OrderItem> items) {
        Set<UUID> missing = new LinkedHashSet<>();
        for (OrderItem item : items) {
            if (item.getCatalogModelId() == null || OrderItemSnapshot.hasStoredImageLink(item.getItemInclude())) {
                continue;
            }
            missing.add(item.getCatalogModelId());
        }
        if (missing.isEmpty()) {
            return Map.of();
        }
        try {
            GetModelsInfo.Response catalog = catalogServiceClient.getModelsInfo(
                    new GetModelsInfo.Request(List.copyOf(missing)));
            if (catalog == null || catalog.models() == null) {
                return Map.of();
            }
            Map<UUID, String> links = new LinkedHashMap<>();
            for (GetModelsInfo.Response.ModelDto model : catalog.models()) {
                if (model.id() != null && model.imageLink() != null && !model.imageLink().isBlank()) {
                    links.put(model.id(), model.imageLink());
                }
            }
            return links;
        } catch (RuntimeException ex) {
            log.warn("Could not load model photos for an order: {}", ex.getMessage());
            return Map.of();
        }
    }

    @Transactional(readOnly = true)
    public GetOrderById.Response getOrderById(UUID orderId, UUID userId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found"));
        if (!userId.equals(order.getUserId()) && !canReadAnyOrder(userId)) {
            throw new ForbiddenException("Order belongs to another user");
        }
        List<OrderItem> orderItems = orderItemRepository.findAllByOrder_Id(orderId);
        Map<UUID, String> imageLinks = imageLinksFor(orderItems);
        return OrderMapper.toDetail(order, orderItems, imageLinks);
    }

    private boolean canReadAnyOrder(UUID userId) {
        PermissionCheck.Response check = authzServiceClient.hasPermission(userId, READ_ANY_ORDER);
        return check != null && check.hasPermission();
    }

    private Pageable pageable(GetOrders.Request request) {
        int page = request.page();
        int size = request.size();
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        Sort.Direction direction = Sort.Direction.fromOptionalString(request.sortDir())
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));
        return PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(request.sortBy()), "id"));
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
}
