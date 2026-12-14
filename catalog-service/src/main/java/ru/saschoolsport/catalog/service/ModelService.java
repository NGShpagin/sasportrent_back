package ru.saschoolsport.catalog.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ru.saschoolsport.catalog.repository.ModelSpecifications;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.catalog.dto.CheckModelAvailability;
import ru.saschoolsport.catalog.dto.GetModelsInfoInternalResponse;
import ru.saschoolsport.catalog.dto.GetModelsResponse;
import ru.saschoolsport.catalog.dto.ModelRequest;
import ru.saschoolsport.catalog.dto.ModelResponse;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.ModelFile;
import ru.saschoolsport.catalog.entity.ModelPickupPoint;
import ru.saschoolsport.catalog.exception.UnresolvedReferenceException;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.repository.CategoryRepository;
import ru.saschoolsport.catalog.repository.ModelFileRepository;
import ru.saschoolsport.catalog.repository.ModelPickupPointRepository;
import ru.saschoolsport.catalog.repository.ModelRepository;
import ru.saschoolsport.catalog.repository.PickupPointRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ModelService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of("name");

    private final ModelRepository modelRepository;
    private final CategoryRepository categoryRepository;
    private final ModelPickupPointRepository modelPickupPointRepository;
    private final PickupPointRepository pickupPointRepository;
    private final ModelFileRepository modelFileRepository;

    @Transactional(readOnly = true)
    public GetModelsResponse getModels(
            int page,
            int size,
            String sortBy,
            String sortDir,
            List<UUID> categoryIds,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean available,
            UUID pickupPointId) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        if (minPrice != null && minPrice.signum() < 0) {
            throw new IllegalArgumentException("min_price must be non-negative");
        }
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new IllegalArgumentException("max_price must be non-negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("min_price must not exceed max_price");
        }
        Sort.Direction direction = Sort.Direction.fromOptionalString(sortDir)
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));

        if (pickupPointId != null && pickupPointRepository.findByIdAndDeletedAtIsNull(pickupPointId).isEmpty()) {
            throw new UnresolvedReferenceException("Pickup point not found");
        }
        List<UUID> categories = categoryIds == null
                ? List.of()
                : categoryIds.stream().filter(Objects::nonNull).distinct().toList();
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(sortBy)));
        Page<Model> models = modelRepository.findAll(
                ModelSpecifications.listed(categories, minPrice, maxPrice, available, pickupPointId),
                pageable);
        List<Model> content = models.getContent();
        return GetModelsResponse.from(
                models,
                availabilityAtPoint(content, pickupPointId),
                imageLinks(content));
    }

    @Transactional(readOnly = true)
    public ModelResponse getModel(UUID modelId) {
        Model model = activeModel(modelId);
        return ModelResponse.fromEntity(model, imageLinks(List.of(model)).get(model.getId()));
    }

    private Map<UUID, Boolean> availabilityAtPoint(List<Model> models, UUID pickupPointId) {
        if (pickupPointId == null) {
            return null;
        }
        List<UUID> ids = models.stream().map(model -> model.getId()).filter(Objects::nonNull).toList();
        Map<UUID, ModelPickupPoint> links = ids.isEmpty()
                ? Map.of()
                : modelPickupPointRepository.findByModelIdsAndPickupPointId(ids, pickupPointId).stream()
                .filter(link -> link.getModel() != null && link.getModel().getId() != null)
                .collect(Collectors.toMap(link -> link.getModel().getId(), Function.identity(), (left, right) -> left));
        Map<UUID, Boolean> availability = new HashMap<>();
        for (Model model : models) {
            ModelPickupPoint link = links.get(model.getId());
            boolean atPoint = Boolean.TRUE.equals(model.getIsAvailable())
                    && link != null
                    && Boolean.TRUE.equals(link.getIsAvailable());
            availability.put(model.getId(), atPoint);
        }
        return availability;
    }

    @Transactional
    public ModelResponse createModel(ModelRequest request) {
        String name = request.getName().trim();
        if (modelRepository.existsByName(name)) {
            throw new EntityExistsException("Model name already exists");
        }
        String imageLink = normalizeImageLink(request.getImageLink());
        Model model = new Model();
        apply(model, request, name);
        Model saved = modelRepository.save(model);
        attachPhoto(saved, imageLink);
        return ModelResponse.fromEntity(saved, imageLinks(List.of(saved)).get(saved.getId()));
    }

    @Transactional
    public void updateModel(UUID modelId, ModelRequest request) {
        String imageLink = normalizeImageLink(request.getImageLink());
        Model model = activeModel(modelId);
        String name = request.getName().trim();
        if (modelRepository.existsByNameAndIdNot(name, modelId)) {
            throw new EntityExistsException("Model name already exists");
        }
        apply(model, request, name);
        attachPhoto(model, imageLink);
    }

    @Transactional
    public void deleteModel(UUID modelId) {
        Model model = activeModel(modelId);
        model.setDeletedAt(Instant.now());
    }

    private Model activeModel(UUID modelId) {
        return modelRepository.findByIdAndDeletedAtIsNull(modelId)
                .orElseThrow(() -> new EntityNotFoundException("Model not found"));
    }

    private void apply(Model model, ModelRequest request, String name) {
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new UnresolvedReferenceException("Category not found"));
        model.setName(name);
        model.setBrand(request.getBrand().trim());
        model.setCategory(category);
        model.setPricePerHour(request.getPricePerHour().setScale(2, RoundingMode.HALF_UP));
        model.setIsAvailable(request.getIsAvailable());
    }

    private void attachPhoto(Model model, String imageLink) {
        if (imageLink == null || model.getId() == null) {
            return;
        }
        List<ModelFile> existing = modelFileRepository.findByModelIdIn(List.of(model.getId()));
        if (existing.isEmpty()) {
            ModelFile file = new ModelFile();
            file.setModel(model);
            file.setLinkFileId(imageLink);
            modelFileRepository.save(file);
            return;
        }
        existing.get(0).setLinkFileId(imageLink);
    }

    private static String normalizeImageLink(String imageLink) {
        if (imageLink == null || imageLink.isBlank()) {
            return null;
        }
        String link = imageLink.trim();
        if (link.length() > 255 || link.chars().anyMatch(Character::isWhitespace) || !link.startsWith("https://")) {
            throw new IllegalArgumentException("imageLink must be an https URL of at most 255 characters");
        }
        return link;
    }

    @Transactional(readOnly = true)
    public GetModelsInfoInternalResponse getModelsInternal(List<UUID> modelIds) {
        if (modelIds == null || modelIds.isEmpty()) {
            return GetModelsInfoInternalResponse.from(List.of(), List.of(), Map.of());
        }

        List<UUID> requested = modelIds.stream().filter(Objects::nonNull).distinct().toList();
        if (requested.isEmpty()) {
            return GetModelsInfoInternalResponse.from(List.of(), List.of(), Map.of());
        }

        Map<UUID, Model> foundById = modelRepository.findActiveByIds(requested).stream()
                .collect(Collectors.toMap(model -> model.getId(), Function.identity()));
        List<Model> found = requested.stream()
                .map(foundById::get)
                .filter(Objects::nonNull)
                .toList();
        List<UUID> notFound = requested.stream()
                .filter(id -> !foundById.containsKey(id))
                .toList();
        return GetModelsInfoInternalResponse.from(found, notFound, imageLinks(found));
    }

    private Map<UUID, String> imageLinks(Collection<Model> models) {
        List<UUID> ids = models.stream().map(model -> model.getId()).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> links = new HashMap<>();
        for (ModelFile file : modelFileRepository.findByModelIdIn(ids)) {
            if (file.getModel() == null || file.getModel().getId() == null) {
                continue;
            }
            String link = file.getLinkFileId();
            if (link == null || link.isBlank()) {
                continue;
            }
            links.putIfAbsent(file.getModel().getId(), link);
        }
        return links;
    }

    @Transactional(readOnly = true)
    public CheckModelAvailability.Response checkModelAvailability(List<UUID> modelIds, UUID pickupPointId) {
        if (pickupPointRepository.findByIdAndDeletedAtIsNull(pickupPointId).isEmpty()) {
            throw new UnresolvedReferenceException("Pickup point not found");
        }
        List<UUID> requested = modelIds == null
                ? List.of()
                : modelIds.stream().filter(Objects::nonNull).distinct().toList();
        if (requested.isEmpty()) {
            return new CheckModelAvailability.Response(List.of(), List.of());
        }

        Map<UUID, Model> foundById = modelRepository.findActiveByIds(requested).stream()
                .collect(Collectors.toMap(model -> model.getId(), Function.identity()));
        Map<UUID, ModelPickupPoint> links = modelPickupPointRepository
                .findByModelIdsAndPickupPointId(requested, pickupPointId).stream()
                .filter(link -> link.getModel() != null && link.getModel().getId() != null)
                .collect(Collectors.toMap(link -> link.getModel().getId(), Function.identity(), (left, right) -> left));

        List<CheckModelAvailability.AvailableModel> available = new ArrayList<>();
        List<CheckModelAvailability.UnavailableModel> unavailable = new ArrayList<>();
        for (UUID modelId : requested) {
            Model model = foundById.get(modelId);
            if (model == null) {
                unavailable.add(unavailable(modelId, "not found"));
                continue;
            }
            if (!Boolean.TRUE.equals(model.getIsAvailable())) {
                unavailable.add(unavailable(modelId, "global unavailable"));
                continue;
            }
            ModelPickupPoint link = links.get(modelId);
            if (link == null || !Boolean.TRUE.equals(link.getIsAvailable())) {
                unavailable.add(unavailable(modelId, "unavailable at point"));
                continue;
            }
            available.add(new CheckModelAvailability.AvailableModel(modelId));
        }
        return new CheckModelAvailability.Response(available, unavailable);
    }

    private static CheckModelAvailability.UnavailableModel unavailable(UUID modelId, String message) {
        return new CheckModelAvailability.UnavailableModel(modelId, message);
    }

    private String resolveSortProperty(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "name";
        }
        if (ALLOWED_SORT_PROPERTIES.contains(sortBy)) {
            return sortBy;
        }
        String camelCase = toCamelCase(sortBy);
        if (ALLOWED_SORT_PROPERTIES.contains(camelCase)) {
            return camelCase;
        }
        throw new IllegalArgumentException(
                "Invalid sort property: " + sortBy + ". Allowed: " + ALLOWED_SORT_PROPERTIES);
    }

    private static String toCamelCase(String snakeCase) {
        if (!snakeCase.contains("_")) {
            return snakeCase;
        }
        StringBuilder result = new StringBuilder();
        boolean upperNext = false;
        for (char ch : snakeCase.toCharArray()) {
            if (ch == '_') {
                upperNext = true;
            } else if (upperNext) {
                result.append(Character.toUpperCase(ch));
                upperNext = false;
            } else {
                result.append(ch);
            }
        }
        return result.toString();
    }

    private Sort sanitizeSort(Sort sort) {
        if (sort.isUnsorted()) {
            return Sort.by(Sort.Direction.ASC, "name");
        }
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_PROPERTIES.contains(order.getProperty())) {
                throw new IllegalArgumentException(
                        "Invalid sort property: " + order.getProperty()
                                + ". Allowed: " + ALLOWED_SORT_PROPERTIES);
            }
        }
        return sort;
    }
}
