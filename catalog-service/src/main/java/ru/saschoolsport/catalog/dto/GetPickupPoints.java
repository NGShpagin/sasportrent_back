package ru.saschoolsport.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.catalog.entity.PickupPoint;
import ru.saschoolsport.web.Pagination;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class GetPickupPoints {

    private GetPickupPoints() {
    }

    public record Request(int page, int size, String sortBy, String sortDir) {
    }

    @Schema(name = "GetPickupPointsResponse")
    @Builder
    public record Response(
            List<PickupPointDto> data,
            Pagination pagination) {

        public static Response from(Page<PickupPoint> page) {
            return Response.builder()
                    .data(page.getContent().stream().map(PickupPointDto::fromEntity).toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        public record PickupPointDto(
                UUID id,
                String name,
                String address,
                String description,
                String metroStation,
                LocalTime openTime,
                LocalTime closeTime) {

            private static PickupPointDto fromEntity(PickupPoint pickupPoint) {
                return PickupPointDto.builder()
                        .id(pickupPoint.getId())
                        .name(pickupPoint.getName())
                        .address(pickupPoint.getAddress())
                        .description(pickupPoint.getDescription())
                        .metroStation(pickupPoint.getMetroStation())
                        .openTime(pickupPoint.getOpenTime())
                        .closeTime(pickupPoint.getCloseTime())
                        .build();
            }
        }
    }
}
