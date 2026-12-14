package ru.saschoolsport.catalog.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.saschoolsport.catalog.dto.*;
import ru.saschoolsport.catalog.service.ModelImageStorage;
import ru.saschoolsport.catalog.service.ModelService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class ModelController {

    private final ModelService modelService;
    private final ModelImageStorage modelImageStorage;

    @GetMapping("/v1/models")
    public ResponseEntity<GetModelsResponse> getModels(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir,
            @RequestParam(value = "category_id", required = false) List<UUID> categoryIds,
            @RequestParam(value = "min_price", required = false) BigDecimal minPrice,
            @RequestParam(value = "max_price", required = false) BigDecimal maxPrice,
            @RequestParam(value = "is_available", required = false) Boolean available,
            @RequestParam(value = "pickup_point_id", required = false) UUID pickupPointId) {
        return ResponseEntity.ok(modelService.getModels(
                page, size, sortBy, sortDir, categoryIds, minPrice, maxPrice, available, pickupPointId));
    }

    @GetMapping("/v1/models/{id}")
    public ResponseEntity<ModelResponse> getModel(@PathVariable("id") UUID modelId) {
        return ResponseEntity.ok(modelService.getModel(modelId));
    }

    @PostMapping(value = "/v1/models/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageLinkResponse> uploadModelPhoto(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(new ImageLinkResponse(modelImageStorage.upload(file)));
    }

    @PostMapping("/v1/models")
    public ResponseEntity<ModelResponse> createModel(@Valid @RequestBody ModelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(modelService.createModel(request));
    }

    @PutMapping("/v1/models/{id}")
    public ResponseEntity<Void> updateModel(@PathVariable("id") UUID modelId,
                                            @Valid @RequestBody ModelRequest request) {
        modelService.updateModel(modelId, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/v1/models/{id}")
    public ResponseEntity<Void> deleteModel(@PathVariable("id") UUID modelId) {
        modelService.deleteModel(modelId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/v1/internal/models/info")
    public ResponseEntity<GetModelsInfoInternalResponse> getModelsInfoInternal(
            @Valid @RequestBody GetModelsInfoInternalRequest request) {
        return ResponseEntity.ok(modelService.getModelsInternal(request.getModelIds()));
    }

    @PostMapping("/v1/models/check-availability")
    public ResponseEntity<CheckModelAvailability.Response> checkModelAvailability(
            @Valid @RequestBody CheckModelAvailability.Request request) {
        return ResponseEntity.ok(modelService.checkModelAvailability(
                request.getModelIds(), request.getPickupPointId()));
    }
}
