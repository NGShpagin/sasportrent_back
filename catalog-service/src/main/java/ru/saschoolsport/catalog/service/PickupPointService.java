package ru.saschoolsport.catalog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.catalog.dto.GetPickupPoints;
import ru.saschoolsport.catalog.entity.PickupPoint;
import ru.saschoolsport.catalog.repository.PickupPointRepository;
import ru.saschoolsport.contracts.catalog.GetPickupPoint;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PickupPointService {

    private final PickupPointRepository pickupPointRepository;

    @Transactional(readOnly = true)
    public Page<PickupPoint> getPickupPoints(GetPickupPoints.Request request) {
        int page = request.page();
        int size = request.size();
        String sortBy = request.sortBy();
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        if (sortBy != null && !sortBy.isBlank() && !"name".equals(sortBy)) {
            throw new IllegalArgumentException("Invalid sort property: " + sortBy + ". Allowed: [name]");
        }
        Sort.Direction direction = Sort.Direction.fromOptionalString(request.sortDir())
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(direction, "name"));
        return pickupPointRepository.findAllByDeletedAtIsNull(pageable);
    }

    @Transactional(readOnly = true)
    public GetPickupPoint.Response getActive(UUID id) {
        return pickupPointRepository.findByIdAndDeletedAtIsNull(id)
                .map(point -> new GetPickupPoint.Response(point.getId(), point.getName()))
                .orElseThrow(() -> new EntityNotFoundException("Pickup point not found"));
    }
}
