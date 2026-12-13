package ru.saschoolsport.catalog.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.saschoolsport.catalog.dto.CheckModelAvailability;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.entity.ModelPickupPoint;
import ru.saschoolsport.catalog.entity.PickupPoint;
import ru.saschoolsport.catalog.exception.UnresolvedReferenceException;
import ru.saschoolsport.catalog.repository.CategoryRepository;
import ru.saschoolsport.catalog.repository.ModelFileRepository;
import ru.saschoolsport.catalog.repository.ModelPickupPointRepository;
import ru.saschoolsport.catalog.repository.ModelRepository;
import ru.saschoolsport.catalog.repository.PickupPointRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModelServiceAvailabilityTest {

    private static final UUID AVAILABLE_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID MISSING_ID = UUID.fromString("30000000-0000-4000-8000-000000000002");
    private static final UUID GLOBAL_ID = UUID.fromString("30000000-0000-4000-8000-000000000003");
    private static final UUID POINT_ID = UUID.fromString("30000000-0000-4000-8000-000000000004");
    private static final UUID PICKUP_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");

    @Mock ModelRepository modelRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock ModelPickupPointRepository modelPickupPointRepository;
    @Mock PickupPointRepository pickupPointRepository;
    @Mock ModelFileRepository modelFileRepository;
    @InjectMocks ModelService service;

    @Test
    void checkModelAvailability_splitsModelsByReason() {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(PICKUP_ID)).thenReturn(Optional.of(new PickupPoint()));
        when(modelRepository.findActiveByIds(any())).thenReturn(List.of(
                model(AVAILABLE_ID, true),
                model(GLOBAL_ID, false),
                model(POINT_ID, true)));
        ModelPickupPoint stocked = link(AVAILABLE_ID, true);
        ModelPickupPoint missingAtPoint = link(POINT_ID, false);
        when(modelPickupPointRepository.findByModelIdsAndPickupPointId(any(), eq(PICKUP_ID)))
                .thenReturn(List.of(stocked, missingAtPoint));

        CheckModelAvailability.Response response = service.checkModelAvailability(
                List.of(AVAILABLE_ID, MISSING_ID, GLOBAL_ID, POINT_ID), PICKUP_ID);

        assertThat(response.getAvailable()).extracting(CheckModelAvailability.AvailableModel::getModelId)
                .containsExactly(AVAILABLE_ID);
        assertThat(response.getUnavailable()).extracting(CheckModelAvailability.UnavailableModel::getModelId)
                .containsExactly(MISSING_ID, GLOBAL_ID, POINT_ID);
        assertThat(response.getUnavailable()).extracting(CheckModelAvailability.UnavailableModel::getMessage)
                .containsExactly("not found", "global unavailable", "unavailable at point");
    }

    @Test
    void checkModelAvailability_missingPickupPointIsUnresolved() {
        when(pickupPointRepository.findByIdAndDeletedAtIsNull(PICKUP_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkModelAvailability(List.of(AVAILABLE_ID), PICKUP_ID))
                .isInstanceOf(UnresolvedReferenceException.class)
                .hasMessage("Pickup point not found");
    }

    private static Model model(UUID id, boolean available) {
        Model model = new Model();
        model.setId(id);
        model.setIsAvailable(available);
        return model;
    }

    private static ModelPickupPoint link(UUID modelId, boolean available) {
        Model model = model(modelId, true);
        ModelPickupPoint link = new ModelPickupPoint();
        link.setModel(model);
        link.setIsAvailable(available);
        return link;
    }
}
