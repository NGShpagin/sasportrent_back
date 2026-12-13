package ru.saschoolsport.cart.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.saschoolsport.cart.client.CatalogServiceClient;
import ru.saschoolsport.cart.dto.GetModelsInfoInternalResponse;
import ru.saschoolsport.cart.entity.Cart;
import ru.saschoolsport.cart.exception.UnresolvedReferenceException;
import ru.saschoolsport.cart.repository.CartItemRepository;
import ru.saschoolsport.cart.repository.CartRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceAddModelTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID CART_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID MODEL_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");

    @Mock CartRepository cartRepository;
    @Mock CartItemRepository cartItemRepository;
    @Mock CatalogServiceClient catalogServiceClient;

    CartService service;

    @BeforeEach
    void setUp() {
        service = new CartService(cartRepository, cartItemRepository, catalogServiceClient);
    }

    @Test
    void addModelToCart_incrementsTheExistingModelInsteadOfInsertingAnotherRow() {
        Cart cart = new Cart();
        cart.setId(CART_ID);
        cart.setUserId(USER_ID);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(catalogServiceClient.getModelsInfo(any())).thenReturn(new GetModelsInfoInternalResponse(
                List.of(new GetModelsInfoInternalResponse.ModelDto(MODEL_ID, "Fischer RC4 Race", null, null, null)),
                List.of()));

        service.addModelToCart(USER_ID, MODEL_ID);

        verify(cartItemRepository).addOrIncrement(CART_ID, MODEL_ID);
        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void addModelToCart_doesNotTouchTheCartWhenTheModelIsMissing() {
        Cart cart = new Cart();
        cart.setId(CART_ID);
        when(cartRepository.findByUserId(USER_ID)).thenReturn(Optional.of(cart));
        when(catalogServiceClient.getModelsInfo(any()))
                .thenReturn(new GetModelsInfoInternalResponse(List.of(), List.of(MODEL_ID)));

        assertThatThrownBy(() -> service.addModelToCart(USER_ID, MODEL_ID))
                .isInstanceOf(UnresolvedReferenceException.class)
                .hasMessage("Model not found");

        verify(cartItemRepository, never()).addOrIncrement(any(), any());
        verify(cartItemRepository, never()).save(any());
    }
}
