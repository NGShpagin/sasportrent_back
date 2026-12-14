package ru.saschoolsport.catalog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.catalog.dto.GetPickupPoints;
import ru.saschoolsport.catalog.service.PickupPointService;
import ru.saschoolsport.contracts.catalog.GetPickupPoint;

import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class PickupPointController {

    private final PickupPointService pickupPointService;

    @GetMapping("/v1/pickup-points")
    public ResponseEntity<GetPickupPoints.Response> getPickupPoints(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir) {
        var request = new GetPickupPoints.Request(page, size, sortBy, sortDir);
        return ResponseEntity.ok(GetPickupPoints.Response.from(pickupPointService.getPickupPoints(request)));
    }

    @GetMapping("/v1/internal/pickup-points/{id}")
    public ResponseEntity<GetPickupPoint.Response> getPickupPoint(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(pickupPointService.getActive(id));
    }
}
