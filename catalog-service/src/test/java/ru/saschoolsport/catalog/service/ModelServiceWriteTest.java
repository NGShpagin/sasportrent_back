package ru.saschoolsport.catalog.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.saschoolsport.catalog.dto.ModelRequest;
import ru.saschoolsport.catalog.dto.ModelResponse;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.exception.UnresolvedReferenceException;
import ru.saschoolsport.catalog.entity.Model;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModelServiceWriteTest {

    private static final UUID MODEL_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID CATEGORY_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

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
    void createModel_savesTheModelInTheGivenCategory() {
        when(modelRepository.existsByName("Ski")).thenReturn(false);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category()));
        when(modelRepository.save(any())).thenAnswer(invocation -> {
            Model saved = invocation.getArgument(0);
            saved.setId(MODEL_ID);
            return saved;
        });

        ModelResponse response = service.createModel(request("Ski", "10"));

        assertThat(response.getId()).isEqualTo(MODEL_ID);
        assertThat(response.getName()).isEqualTo("Ski");
        assertThat(response.getBrand()).isEqualTo("Atomic");
        assertThat(response.getCategory().getId()).isEqualTo(CATEGORY_ID);
        assertThat(response.getPricePerHour()).isEqualByComparingTo("10.00");
        assertThat(response.getIsAvailable()).isTrue();
    }

    @Test
    void createModel_duplicateNameIsConflict() {
        when(modelRepository.existsByName("Ski")).thenReturn(true);

        assertThatThrownBy(() -> service.createModel(request("Ski", "10")))
                .isInstanceOf(EntityExistsException.class)
                .hasMessage("Model name already exists");
        verify(modelRepository, never()).save(any());
    }

    @Test
    void createModel_missingCategoryIsNotFound() {
        when(modelRepository.existsByName("Ski")).thenReturn(false);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createModel(request("Ski", "10")))
                .isInstanceOf(UnresolvedReferenceException.class)
                .hasMessage("Category not found");
    }

    @Test
    void updateModel_replacesTheFields() {
        Model model = existing();
        when(modelRepository.findByIdAndDeletedAtIsNull(MODEL_ID)).thenReturn(Optional.of(model));
        when(modelRepository.existsByNameAndIdNot("Board", MODEL_ID)).thenReturn(false);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category()));

        service.updateModel(MODEL_ID, request("Board", "15.5"));

        assertThat(model.getName()).isEqualTo("Board");
        assertThat(model.getPricePerHour()).isEqualByComparingTo("15.50");
        assertThat(model.getIsAvailable()).isTrue();
    }

    @Test
    void updateModel_missingModelIsNotFound() {
        when(modelRepository.findByIdAndDeletedAtIsNull(MODEL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateModel(MODEL_ID, request("Ski", "10")))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Model not found");
    }

    @Test
    void deleteModel_marksTheModelDeleted() {
        Model model = existing();
        when(modelRepository.findByIdAndDeletedAtIsNull(MODEL_ID)).thenReturn(Optional.of(model));

        service.deleteModel(MODEL_ID);

        assertThat(model.getDeletedAt()).isNotNull();
        verify(modelRepository, never()).delete(any(Model.class));
    }

    private static ModelRequest request(String name, String price) {
        return new ModelRequest(name, "Atomic", CATEGORY_ID, new BigDecimal(price), true);
    }

    private static Category category() {
        Category category = new Category();
        category.setId(CATEGORY_ID);
        category.setName("Winter");
        return category;
    }

    private static Model existing() {
        Model model = new Model();
        model.setId(MODEL_ID);
        model.setName("Ski");
        model.setBrand("Atomic");
        model.setCategory(category());
        model.setPricePerHour(new BigDecimal("10.00"));
        model.setIsAvailable(false);
        return model;
    }
}
