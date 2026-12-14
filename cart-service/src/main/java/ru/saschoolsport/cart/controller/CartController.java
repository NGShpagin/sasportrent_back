package ru.saschoolsport.cart.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.saschoolsport.cart.dto.*;
import ru.saschoolsport.cart.service.CartService;

import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping("/v1/cart")
    public ResponseEntity<GetUserCart.Response> getUserCart(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(cartService.getUserCart(userId));
    }

    @PutMapping("/v1/cart")
    public ResponseEntity<UpdateUserCart.Response> updateUserCart(@RequestHeader("X-User-Id") UUID userId,
                                                                 @Valid @RequestBody UpdateUserCart.Request request) {
        return ResponseEntity.ok(cartService.updateCart(userId, request));
    }

    @PatchMapping("/v1/cart-items/{id}")
    public ResponseEntity<Void> updateUserCartItemQuantity(@RequestHeader("X-User-Id") UUID userId,
                                                           @PathVariable(name = "id") UUID cartItemId,
                                                           @Valid @RequestBody UpdateUserCartItemQuantity.Request request) {
        cartService.updateCartItemQuantity(userId, cartItemId, request.totalQuantity());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/v1/cart-items")
    public ResponseEntity<Void> addModelToCart(@RequestHeader("X-User-Id") UUID userId,
                                               @Valid @RequestBody AddItemToCart.Request request) {
        cartService.addModelToCart(userId, request.modelId());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/v1/cart-items/{id}")
    public ResponseEntity<Void> deleteItemToCart(@RequestHeader("X-User-Id") UUID userId,
                                                 @PathVariable("id") UUID id) {
        cartService.deleteCartItem(userId, id);
        return ResponseEntity.ok().build();
    }
}
