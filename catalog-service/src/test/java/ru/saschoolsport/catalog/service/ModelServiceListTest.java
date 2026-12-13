package ru.saschoolsport.catalog.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import ru.saschoolsport.catalog.dto.GetModelsResponse;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.entity.ModelPickupPoint;
import ru.saschoolsport.catalog.entity.PickupPoint;
import ru.saschoolsport.catalog.exception.UnresolvedReferenceException;
import ru.saschoolsport.catalog.repository.CategoryRepository;
import ru.saschoolsport.catalog.repository.ModelPickupPointRepository;
import ru.saschoolsport.catalog.repository.ModelRepository;
import ru.saschoolsport.catalog.repository.PickupPointRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModelServiceListTest {

    private static final UUID CATEGORY_ID = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID MODEL_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID POINT_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");

    @Mock ModelRepository modelRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock ModelPickupPointRepository modelPickupPointRepository;
    @Mock PickupPointRepository pickupPointRepository;
    @InjectMocks ModelService service;

    @Test
    void getModels_passesFiltersToRepository() {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(POINT_ID)).thenReturn(Optional.of(new PickupPoint()));
        when(modelRepository.findActive(
                eq(true), eq(List.of(CATEGORY_ID)), eq(new BigDecimal("200")), eq(new BigDecimal("2000")),
                eq(true), eq(true), eq(true), eq(false), eq(POINT_ID), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.getModels(1, 10, "name", "asc", List.of(CATEGORY_ID), new BigDecimal("200"), new BigDecimal("2000"), true, POINT_ID);

        verify(modelRepository).findActive(
                eq(true), eq(List.of(CATEGORY_ID)), eq(new BigDecimal("200")), eq(new BigDecimal("2000")),
                eq(true), eq(true), eq(true), eq(false), eq(POINT_ID), any(Pageable.class));
    }

    @Test
    void getModels_withoutFiltersAsksForTheWholeActiveCatalog() {
        when(modelRepository.findActive(
                eq(false), any(), isNull(), isNull(), eq(false), eq(false), eq(false), eq(false), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.getModels(1, 10, "name", "asc", null, null, null, null, null);

        verify(modelRepository).findActive(
                eq(false), any(), isNull(), isNull(), eq(false), eq(false), eq(false), eq(false), isNull(), any(Pageable.class));
    }

    @Test
    void getModels_missingPickupPointIsUnresolved() {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(POINT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getModels(1, 10, "name", "asc", null, null, null, null, POINT_ID))
                .isInstanceOf(UnresolvedReferenceException.class)
                .hasMessage("Pickup point not found");
    }

    @Test
    void getModels_rejectsInvertedPriceRange() {
        assertThatThrownBy(() -> service.getModels(
                1, 10, "name", "asc", null, new BigDecimal("500"), new BigDecimal("100"), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("min_price must not exceed max_price");
    }

    @Test
    void listResponse_includesAvailabilityFromTheModel() throws Exception {
        Category category = new Category();
        category.setId(CATEGORY_ID);
        category.setName("Лыжи");
        Model model = new Model();
        model.setId(MODEL_ID);
        model.setName("Atomic Redster");
        model.setBrand("Atomic");
        model.setCategory(category);
        model.setPricePerHour(new BigDecimal("350.00"));
        model.setIsAvailable(false);

        String json = new ObjectMapper().writeValueAsString(GetModelsResponse.from(new PageImpl<>(List.of(model))));

        assertThat(json).contains("\"isAvailable\":false");
        assertThat(json).contains(MODEL_ID.toString());
    }

    @Test
    void getModels_availabilityFollowsTheSelectedPickupPoint() throws Exception {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(POINT_ID)).thenReturn(Optional.of(new PickupPoint()));
        Category category = new Category();
        category.setId(CATEGORY_ID);
        category.setName("Лыжи");
        Model model = new Model();
        model.setId(MODEL_ID);
        model.setName("Atomic Redster");
        model.setBrand("Atomic");
        model.setCategory(category);
        model.setPricePerHour(new BigDecimal("350.00"));
        model.setIsAvailable(true);
        when(modelRepository.findActive(
                eq(false), any(), isNull(), isNull(), eq(false), eq(false), eq(false), eq(false), eq(POINT_ID), any()))
                .thenReturn(new PageImpl<>(List.of(model)));
        ModelPickupPoint link = new ModelPickupPoint();
        link.setModel(model);
        link.setIsAvailable(false);
        when(modelPickupPointRepository.findByModelIdsAndPickupPointId(any(), eq(POINT_ID)))
                .thenReturn(List.of(link));

        GetModelsResponse response = service.getModels(1, 10, "name", "asc", null, null, null, null, POINT_ID);

        String json = new ObjectMapper().writeValueAsString(response);
        assertThat(json).contains("\"isAvailable\":false");
    }
}
