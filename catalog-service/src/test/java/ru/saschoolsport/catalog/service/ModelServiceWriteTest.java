package ru.saschoolsport.catalog.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.saschoolsport.catalog.dto.CatalogModel;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.entity.ModelFile;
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

        CatalogModel.Response response = service.createModel(request("Ski", "10"));

        assertThat(response.id()).isEqualTo(MODEL_ID);
        assertThat(response.name()).isEqualTo("Ski");
        assertThat(response.brand()).isEqualTo("Atomic");
        assertThat(response.category().id()).isEqualTo(CATEGORY_ID);
        assertThat(response.pricePerHour()).isEqualByComparingTo("10.00");
        assertThat(response.isAvailable()).isTrue();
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
    void createModel_storesTheImageLink() {
        when(modelRepository.existsByName("Ski")).thenReturn(false);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category()));
        when(modelRepository.save(any())).thenAnswer(invocation -> {
            Model saved = invocation.getArgument(0);
            saved.setId(MODEL_ID);
            return saved;
        });
        String link = "https://s3.example/models/ski.jpg";
        CatalogModel.Request body = request("Ski", "10", link);

        service.createModel(body);

        ArgumentCaptor<ModelFile> file = ArgumentCaptor.forClass(ModelFile.class);
        verify(modelFileRepository).save(file.capture());
        assertThat(file.getValue().getLinkFileId()).isEqualTo(link);
        assertThat(file.getValue().getModel().getId()).isEqualTo(MODEL_ID);
    }

    @Test
    void updateModel_replacesTheImageLink() {
        Model model = existing();
        ModelFile file = new ModelFile();
        file.setModel(model);
        file.setLinkFileId("https://s3.example/models/old.jpg");
        when(modelRepository.findByIdAndDeletedAtIsNull(MODEL_ID)).thenReturn(Optional.of(model));
        when(modelRepository.existsByNameAndIdNot("Board", MODEL_ID)).thenReturn(false);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category()));
        when(modelFileRepository.findByModelIdIn(List.of(MODEL_ID))).thenReturn(List.of(file));
        CatalogModel.Request body = request("Board", "15.5", "https://s3.example/models/new.jpg");

        service.updateModel(MODEL_ID, body);

        assertThat(file.getLinkFileId()).isEqualTo("https://s3.example/models/new.jpg");
        verify(modelFileRepository, never()).save(any());
    }

    @Test
    void updateModel_blankImageLinkLeavesThePhoto() {
        Model model = existing();
        when(modelRepository.findByIdAndDeletedAtIsNull(MODEL_ID)).thenReturn(Optional.of(model));
        when(modelRepository.existsByNameAndIdNot("Board", MODEL_ID)).thenReturn(false);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category()));

        service.updateModel(MODEL_ID, request("Board", "15.5"));

        verify(modelFileRepository, never()).save(any());
    }

    @Test
    void createModel_rejectsAnInvalidImageLink() {
        CatalogModel.Request body = request("Ski", "10", "http://s3.example/models/ski.jpg");

        assertThatThrownBy(() -> service.createModel(body))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("imageLink must be an https URL of at most 255 characters");
        verify(modelRepository, never()).save(any());
    }

    @Test
    void deleteModel_marksTheModelDeleted() {
        Model model = existing();
        when(modelRepository.findByIdAndDeletedAtIsNull(MODEL_ID)).thenReturn(Optional.of(model));

        service.deleteModel(MODEL_ID);

        assertThat(model.getDeletedAt()).isNotNull();
        verify(modelRepository, never()).delete(any(Model.class));
    }

    private static CatalogModel.Request request(String name, String price) {
        return request(name, price, null);
    }

    private static CatalogModel.Request request(String name, String price, String imageLink) {
        return new CatalogModel.Request(name, "Atomic", CATEGORY_ID, new BigDecimal(price), true, imageLink);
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
