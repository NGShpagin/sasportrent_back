package ru.saschoolsport.cart.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.saschoolsport.cart.service.CartService;
import ru.saschoolsport.contracts.cart.CreateCart;
import ru.saschoolsport.contracts.cart.GetCart;

import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class InternalCartController {

    private final CartService cartService;

    @GetMapping("/v1/internal/cart")
    public ResponseEntity<GetCart.Response> internalGetUserCart(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(cartService.internalGetUserCart(userId));
    }

    @PostMapping("/v1/internal/cart")
    public ResponseEntity<Void> internalCreateUserCart(@Valid @RequestBody CreateCart.Request request) {
        cartService.createCart(request.userId());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/v1/internal/cart")
    public ResponseEntity<Void> clearUserCart(@RequestHeader("X-User-Id") UUID userId) {
        cartService.clearUserCart(userId);
        return ResponseEntity.noContent().build();
    }
}
