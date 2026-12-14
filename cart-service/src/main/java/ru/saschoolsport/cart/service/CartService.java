package ru.saschoolsport.cart.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.cart.client.CatalogServiceClient;
import ru.saschoolsport.cart.dto.*;
import ru.saschoolsport.cart.entity.Cart;
import ru.saschoolsport.cart.entity.CartItem;
import ru.saschoolsport.cart.exception.UnresolvedReferenceException;
import ru.saschoolsport.cart.repository.CartItemRepository;
import ru.saschoolsport.cart.repository.CartRepository;
import ru.saschoolsport.contracts.cart.GetCart;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CatalogServiceClient catalogServiceClient;

    public GetUserCart.Response getUserCart(UUID userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Cart not found"));
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());
        Map<UUID, GetModelsInfo.Response.ModelDto> models = loadModels(cartItems);

        List<GetUserCart.Response.CartItemDto> items = cartItems.stream()
                .map(item -> GetUserCart.Response.CartItemDto.fromEntity(item, models.get(item.getEquipmentId())))
                .toList();
        return GetUserCart.Response.fromEntity(cart, items);
    }

    @Transactional
    public void updateCartItemQuantity(UUID userId, UUID cartItemId, int quantity) {
        CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new EntityNotFoundException("Cart item not found"));
        if (cartItem.getCart() == null || !userId.equals(cartItem.getCart().getUserId())) {
            throw new EntityNotFoundException("Cart item not found");
        }
        cartItem.setQuantity(quantity);
    }

    @Transactional
    public UpdateUserCart.Response updateCart(UUID userId, UpdateUserCart.Request req) {
        if (req.rentDurationHours() == null
                && req.rentStartDate() == null
                && req.pickupPointId() == null) {
            throw new IllegalArgumentException(
                    "rentStartDate, rentDurationHours or pickupPointId is required");
        }
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Cart not found"));
        cart.setRentalStart(req.rentStartDate());
        cart.setRentDurationHours(req.rentDurationHours());
        cart.setPickupPointId(req.pickupPointId());
        cartRepository.save(cart);
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());
        Map<UUID, GetModelsInfo.Response.ModelDto> models = loadModels(cartItems);

        List<UpdateUserCart.Response.CartItemDto> items = cartItems.stream()
                .map(item -> UpdateUserCart.Response.CartItemDto.fromEntity(item, models.get(item.getEquipmentId())))
                .toList();
        return UpdateUserCart.Response.fromEntity(cart, items);
    }

    @Transactional
    public void createCart(UUID userId) {
        cartRepository.insertIfAbsent(userId);
    }

    public GetCart.Response internalGetUserCart(UUID userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Cart not found"));
        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());

        List<GetCart.Response.Item> items = cartItems.stream()
                .map(item -> new GetCart.Response.Item(item.getEquipmentId(), item.getQuantity()))
                .toList();
        return GetCart.Response.builder()
                .cartId(cart.getId())
                .rentStartDate(cart.getRentalStart())
                .rentDurationHours(cart.getRentDurationHours())
                .pickupPointId(cart.getPickupPointId())
                .items(items)
                .build();
    }

    @Transactional
    public void clearUserCart(UUID userId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Cart not found"));
        cartItemRepository.deleteAllByCart_Id(cart.getId());
        cart.setRentalStart(null);
        cart.setRentDurationHours(null);
        cart.setPickupPointId(null);
    }

    @Transactional
    public void addModelToCart(UUID userId, UUID modelId) {
        cartRepository.insertIfAbsent(userId);
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Cart not found"));
        GetModelsInfo.Response info = catalogServiceClient.getModelsInfo(
                new GetModelsInfo.Request(Collections.singletonList(modelId)));
        if (info.models() == null || info.models().isEmpty()) {
            throw new UnresolvedReferenceException("Model not found");
        }
        cartItemRepository.addOrIncrement(cart.getId(), modelId);
    }

    @Transactional
    public void deleteCartItem(UUID userId, UUID cartItemId) {
        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new EntityNotFoundException("Cart item not found"));
        if (item.getCart() == null || !userId.equals(item.getCart().getUserId())) {
            throw new EntityNotFoundException("Cart item not found");
        }
        cartItemRepository.delete(item);
    }

    private Map<UUID, GetModelsInfo.Response.ModelDto> loadModels(List<CartItem> cartItems) {
        List<UUID> modelIds = cartItems.stream()
                .map(item -> item.getEquipmentId())
                .distinct()
                .toList();
        if (modelIds.isEmpty()) {
            return Map.of();
        }
        GetModelsInfo.Response info = catalogServiceClient.getModelsInfo(
                new GetModelsInfo.Request(modelIds));
        if (info.models() == null) {
            return Map.of();
        }
        return info.models().stream()
                .filter(model -> model.id() != null)
                .collect(Collectors.toMap(
                        model -> model.id(),
                        Function.identity(),
                        (left, right) -> left));
    }
}
