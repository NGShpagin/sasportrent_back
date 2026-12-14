package ru.saschoolsport.order.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.contracts.order.GetOrderNumbers;
import ru.saschoolsport.order.service.OrderQueryService;

@RestController
@RequiredArgsConstructor
public class InternalOrderController {

    private final OrderQueryService queryService;

    @PostMapping("/v1/internal/orders/numbers")
    public GetOrderNumbers.Response getOrderNumbers(@Valid @RequestBody GetOrderNumbers.Request request) {
        return queryService.getOrderNumbers(request);
    }
}
