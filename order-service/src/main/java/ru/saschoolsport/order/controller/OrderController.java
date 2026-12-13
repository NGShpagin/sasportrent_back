package ru.saschoolsport.order.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.saschoolsport.order.dto.CreateOrderRequest;
import ru.saschoolsport.order.dto.CreateOrderResponse;
import ru.saschoolsport.order.dto.GetOrderByIdResponse;
import ru.saschoolsport.order.dto.GetOrdersResponse;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.order.service.OrderService;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping("/v1/orders")
    public ResponseEntity<GetOrdersResponse> getOrders(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "updatedAt") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "desc") String sortDir) {
        return ResponseEntity.ok(orderService.getOrders(page, size, sortBy, sortDir));
    }

    @PostMapping("/v1/orders")
    public ResponseEntity<CreateOrderResponse> createOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                                           @Valid @RequestBody CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(request, userId));
    }

    @PostMapping("/v1/orders/{id}/cancel")
    public ResponseEntity<Void> cancelOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                            @PathVariable("id") UUID orderId) {
        orderService.cancelOrder(orderId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/orders/{id}/issue")
    public ResponseEntity<Void> issueOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                            @PathVariable("id") UUID orderId) {
        orderService.issueOrder(orderId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/orders/{id}/return")
    public ResponseEntity<Void> returnOrder(@RequestHeader(value = "X-User-Id") UUID userId,
                                            @PathVariable("id") UUID orderId) {
        orderService.completeOrder(orderId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/v1/me/orders")
    public ResponseEntity<GetOrdersResponse> getMyOrders(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "updatedAt") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "desc") String sortDir,
            @RequestParam(value = "status", required = false) List<OrderStatus> statuses) {
        return ResponseEntity.ok(orderService.getMyOrders(userId, page, size, sortBy, sortDir, statuses));
    }

    @GetMapping("/v1/orders/{orderId}")
    public ResponseEntity<GetOrderByIdResponse> getOrderById(@RequestHeader(value = "X-User-Id") UUID userId,
                                                             @PathVariable("orderId") UUID orderId) {
        return ResponseEntity.ok(orderService.getOrderById(orderId, userId));
    }
}
