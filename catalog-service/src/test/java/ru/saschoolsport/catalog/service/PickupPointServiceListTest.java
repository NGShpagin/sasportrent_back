package ru.saschoolsport.catalog.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import ru.saschoolsport.catalog.dto.GetPickupPoints;
import ru.saschoolsport.catalog.entity.PickupPoint;
import ru.saschoolsport.catalog.repository.PickupPointRepository;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PickupPointServiceListTest {

    private static final UUID POINT_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");

    @Mock PickupPointRepository pickupPointRepository;
    @InjectMocks PickupPointService service;

    @Test
    void getPickupPoints_returnsActivePointsForTheClient() {
        PickupPoint point = new PickupPoint();
        point.setId(POINT_ID);
        point.setName("Школа №57");
        point.setAddress("Москва, ул. Хамовнический Вал, 26");
        point.setDescription("Выдача инвентаря в холле первого этажа");
        point.setMetroStation("Спортивная");
        point.setOpenTime(LocalTime.of(9, 0));
        point.setCloseTime(LocalTime.of(20, 0));
        when(pickupPointRepository.findAllByDeletedAtIsNull(any()))
                .thenReturn(new PageImpl<>(List.of(point), PageRequest.of(0, 10), 1));

        GetPickupPoints.Response response = GetPickupPoints.Response.from(
                service.getPickupPoints(new GetPickupPoints.Request(1, 10, "name", "asc")));

        assertThat(response.data()).hasSize(1);
        GetPickupPoints.Response.PickupPointDto dto = response.data().get(0);
        assertThat(dto.id()).isEqualTo(POINT_ID);
        assertThat(dto.name()).isEqualTo("Школа №57");
        assertThat(dto.address()).isEqualTo("Москва, ул. Хамовнический Вал, 26");
        assertThat(dto.metroStation()).isEqualTo("Спортивная");
        assertThat(dto.openTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(dto.closeTime()).isEqualTo(LocalTime.of(20, 0));
        assertThat(response.pagination().totalElements()).isEqualTo(1);
    }
}
