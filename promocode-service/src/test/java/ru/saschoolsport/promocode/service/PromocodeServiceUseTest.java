package ru.saschoolsport.promocode.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import ru.saschoolsport.promocode.client.UserServiceClient;
import ru.saschoolsport.promocode.entity.Promocode;
import ru.saschoolsport.promocode.repository.PromocodeRepository;
import ru.saschoolsport.promocode.repository.PromocodeUsedRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromocodeServiceUseTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PROMO_ID = UUID.fromString("70000000-0000-4000-8000-000000000002");
    private static final UUID SKI = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID BOARD = UUID.fromString("10000000-0000-4000-8000-000000000002");
    private static final UUID SKI_LINE = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID BOARD_LINE = UUID.fromString("30000000-0000-4000-8000-000000000002");

    @Mock PromocodeRepository promocodeRepository;
    @Mock PromocodeUsedRepository promocodeUsedRepository;
    @Mock UserServiceClient userServiceClient;

    PromocodeService service;

    @BeforeEach
    void setUp() {
        service = new PromocodeService(promocodeRepository, promocodeUsedRepository, userServiceClient);
    }

    @Test
    void use_discountsOnlyTheMatchingCategoryWhenCountAndSumAreMet() {
        promocode(Map.of(
                "categoryIds", List.of(SKI.toString()),
                "itemCount", 2,
                "minSum", new BigDecimal("100.00")));
        UsePromocode.Request request = new UsePromocode.Request("SKI20", USER_ID, List.of(
                line(SKI_LINE, SKI, 2, "120.00"),
                line(BOARD_LINE, BOARD, 5, "500.00")));

        UsePromocode.Response response = service.use(request);

        assertThat(response.discountAmount()).isEqualByComparingTo("24.00");
        assertThat(response.lines()).hasSize(1);
        assertThat(response.lines().get(0).lineId()).isEqualTo(SKI_LINE);
        assertThat(response.lines().get(0).discountAmount()).isEqualByComparingTo("24.00");
        verify(promocodeUsedRepository).save(any());
    }

    @Test
    void preview_returnsTheDiscountWithoutRecordingUse() {
        promocode(Map.of());
        UsePromocode.Request request = new UsePromocode.Request("SKI20", USER_ID, List.of(
                line(SKI_LINE, SKI, 1, "100.00")));

        UsePromocode.Response response = service.preview(request);

        assertThat(response.discountAmount()).isEqualByComparingTo("20.00");
        assertThat(response.percent()).isEqualTo(20);
        verify(promocodeUsedRepository, never()).save(any());
    }

    @Test
    void use_countsQuantityAcrossMatchingLines() {
        promocode(Map.of("itemCount", 3, "minSum", 50));
        UsePromocode.Request request = new UsePromocode.Request("SKI20", USER_ID, List.of(
                line(SKI_LINE, SKI, 2, "40.00"),
                line(BOARD_LINE, BOARD, 1, "20.00")));

        UsePromocode.Response response = service.use(request);

        assertThat(response.discountAmount()).isEqualByComparingTo("12.00");
        assertThat(response.lines()).hasSize(2);
    }

    @Test
    void use_rejectsWhenThereAreFewerItemsThanRequired() {
        promocode(Map.of("categoryIds", List.of(SKI.toString()), "itemCount", 3));
        UsePromocode.Request request = new UsePromocode.Request("SKI20", USER_ID, List.of(
                line(SKI_LINE, SKI, 2, "200.00"),
                line(BOARD_LINE, BOARD, 4, "400.00")));

        assertThatThrownBy(() -> service.use(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Promocode requires at least 3 items");
        verify(promocodeUsedRepository, never()).save(any());
    }

    @Test
    void use_rejectsWhenTheMatchingSumIsBelowTheMinimum() {
        promocode(Map.of("minSum", "150.50"));
        UsePromocode.Request request = new UsePromocode.Request("SKI20", USER_ID, List.of(
                line(SKI_LINE, SKI, 2, "150.49")));

        assertThatThrownBy(() -> service.use(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Promocode requires a minimum amount of 150.50");
        verify(promocodeUsedRepository, never()).save(any());
    }

    @Test
    void use_rejectsWhenNoLineMatchesTheCategory() {
        promocode(Map.of("categoryIds", List.of(SKI.toString()), "minSum", "1.00"));
        UsePromocode.Request request = new UsePromocode.Request("SKI20", USER_ID, List.of(
                line(BOARD_LINE, BOARD, 3, "300.00")));

        assertThatThrownBy(() -> service.use(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Promocode does not apply to any line");
        verify(promocodeUsedRepository, never()).save(any());
    }

    private void promocode(Map<String, Object> conditions) {
        Promocode promocode = new Promocode();
        promocode.setId(PROMO_ID);
        promocode.setCode("SKI20");
        promocode.setStartDate(LocalDate.now().minusDays(1));
        promocode.setEndDate(LocalDate.now().plusDays(1));
        promocode.setPercent(20);
        promocode.setIsActive(true);
        promocode.setConditions(conditions);
        lenient().when(promocodeRepository.findByCode("SKI20")).thenReturn(Optional.of(promocode));
        lenient().when(promocodeRepository.findByCodeForUpdate("SKI20")).thenReturn(Optional.of(promocode));
        when(promocodeUsedRepository.existsByPromocode_IdAndUserId(PROMO_ID, USER_ID)).thenReturn(false);
    }

    private static UsePromocode.Request.Line line(UUID lineId, UUID categoryId, int quantity, String amount) {
        return new UsePromocode.Request.Line(lineId, lineId, categoryId, quantity, new BigDecimal(amount));
    }
}
