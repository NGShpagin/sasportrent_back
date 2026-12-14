package ru.saschoolsport.catalog.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import ru.saschoolsport.catalog.dto.GetModels;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.entity.ModelFile;
import ru.saschoolsport.catalog.entity.ModelPickupPoint;
import ru.saschoolsport.catalog.entity.PickupPoint;
import ru.saschoolsport.catalog.exception.UnresolvedReferenceException;
import ru.saschoolsport.catalog.repository.CategoryRepository;
import ru.saschoolsport.catalog.repository.ModelFileRepository;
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
import static org.mockito.Mockito.lenient;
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
    @Mock ModelFileRepository modelFileRepository;
    @InjectMocks ModelService service;

    @BeforeEach
    void emptyPhotos() {
        lenient().when(modelFileRepository.findByModelIdIn(any())).thenReturn(List.of());
    }

    @Test
    void getModels_passesFiltersToRepository() {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(POINT_ID)).thenReturn(Optional.of(new PickupPoint()));
        when(modelRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getModels(new GetModels.Request(
                1, 10, "name", "asc", List.of(CATEGORY_ID), new BigDecimal("200"), new BigDecimal("2000"), true, POINT_ID));

        verify(modelRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void getModels_withoutFiltersAsksForTheWholeActiveCatalog() {
        when(modelRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getModels(new GetModels.Request(1, 10, "name", "asc", null, null, null, null, null));

        verify(modelRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void getModels_missingPickupPointIsUnresolved() {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(POINT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getModels(new GetModels.Request(1, 10, "name", "asc", null, null, null, null, POINT_ID)))
                .isInstanceOf(UnresolvedReferenceException.class)
                .hasMessage("Pickup point not found");
    }

    @Test
    void getModels_rejectsInvertedPriceRange() {
        assertThatThrownBy(() -> service.getModels(new GetModels.Request(
                1, 10, "name", "asc", null, new BigDecimal("500"), new BigDecimal("100"), null, null)))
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

        String json = new ObjectMapper().writeValueAsString(GetModels.Response.from(new PageImpl<>(List.of(model))));

        assertThat(json).contains("\"isAvailable\":false");
        assertThat(json).contains("\"imageLink\":null");
        assertThat(json).contains(MODEL_ID.toString());
    }

    @Test
    void getModels_includesTheFirstImageLink() throws Exception {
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
        when(modelRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(model)));
        ModelFile first = new ModelFile();
        first.setModel(model);
        first.setLinkFileId("https://s3.example/models/atomic.jpg");
        ModelFile second = new ModelFile();
        second.setModel(model);
        second.setLinkFileId("https://s3.example/models/other.jpg");
        when(modelFileRepository.findByModelIdIn(any())).thenReturn(List.of(first, second));

        String json = new ObjectMapper().writeValueAsString(
                service.getModels(new GetModels.Request(1, 10, "name", "asc", null, null, null, null, null)));

        assertThat(json).contains("\"imageLink\":\"https://s3.example/models/atomic.jpg\"");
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
        when(modelRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(model)));
        ModelPickupPoint link = new ModelPickupPoint();
        link.setModel(model);
        link.setIsAvailable(false);
        when(modelPickupPointRepository.findByModelIdsAndPickupPointId(any(), eq(POINT_ID)))
                .thenReturn(List.of(link));

        GetModels.Response response = service.getModels(new GetModels.Request(1, 10, "name", "asc", null, null, null, null, POINT_ID));

        String json = new ObjectMapper().writeValueAsString(response);
        assertThat(json).contains("\"isAvailable\":false");
    }
}
