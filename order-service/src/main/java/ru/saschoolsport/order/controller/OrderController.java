package ru.saschoolsport.order.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.saschoolsport.order.dto.CreateOrder;
import ru.saschoolsport.order.dto.GetOrderById;
import ru.saschoolsport.order.dto.GetOrders;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.service.OrderCancellationService;
import ru.saschoolsport.order.service.OrderCreationService;
import ru.saschoolsport.order.service.OrderQueryService;
import ru.saschoolsport.order.service.OrderRentalService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class OrderController {

    private final OrderQueryService queryService;
    private final OrderRentalService rentalService;
    private final OrderCancellationService cancellationService;
    private final OrderCreationService creationService;

    @GetMapping("/v1/orders")
    public ResponseEntity<GetOrders.Response> getOrders(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "updatedAt") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "desc") String sortDir,
            @RequestParam(value = "search", required = false) String search) {
        var request = new GetOrders.Request(page, size, sortBy, sortDir, search);
        return ResponseEntity.ok(queryService.getOrders(request));
    }

    @PostMapping("/v1/orders")
    public ResponseEntity<CreateOrder.Response> createOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                                           @Valid @RequestBody CreateOrder.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(creationService.createOrder(request, userId));
    }

    @PostMapping("/v1/orders/{id}/cancel")
    public ResponseEntity<Void> cancelOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                            @PathVariable("id") UUID orderId) {
        cancellationService.cancelOrder(orderId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/orders/{id}/issue")
    public ResponseEntity<Void> issueOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                            @PathVariable("id") UUID orderId) {
        rentalService.issueOrder(orderId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/orders/{id}/return")
    public ResponseEntity<Void> returnOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                            @PathVariable("id") UUID orderId) {
        rentalService.completeOrder(orderId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/v1/me/orders")
    public ResponseEntity<GetOrders.Response> getMyOrders(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "updatedAt") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "desc") String sortDir,
            @RequestParam(value = "status", required = false) List<OrderStatus> statuses) {
        var request = new GetOrders.Request(page, size, sortBy, sortDir);
        return ResponseEntity.ok(queryService.getMyOrders(userId, request, statuses));
    }

    @GetMapping("/v1/orders/{orderId}")
    public ResponseEntity<GetOrderById.Response> getOrderById(@RequestHeader(value = "X-User-Id") UUID userId,
                                                             @PathVariable("orderId") UUID orderId) {
        return ResponseEntity.ok(queryService.getOrderById(orderId, userId));
    }
}
