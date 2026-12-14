package ru.saschoolsport.catalog.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.catalog.dto.CatalogModel;
import ru.saschoolsport.catalog.dto.GetModels;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.entity.ModelFile;
import ru.saschoolsport.catalog.entity.ModelPickupPoint;
import ru.saschoolsport.catalog.exception.UnresolvedReferenceException;
import ru.saschoolsport.catalog.repository.CategoryRepository;
import ru.saschoolsport.catalog.repository.ModelFileRepository;
import ru.saschoolsport.catalog.repository.ModelPickupPointRepository;
import ru.saschoolsport.catalog.repository.ModelRepository;
import ru.saschoolsport.catalog.repository.ModelSpecifications;
import ru.saschoolsport.catalog.repository.PickupPointRepository;
import ru.saschoolsport.contracts.catalog.CheckModelAvailability;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;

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
    public GetModels.Response getModels(GetModels.Request request) {
        int page = request.page();
        int size = request.size();
        BigDecimal minPrice = request.minPrice();
        BigDecimal maxPrice = request.maxPrice();
        UUID pickupPointId = request.pickupPointId();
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
        Sort.Direction direction = Sort.Direction.fromOptionalString(request.sortDir())
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));

        if (pickupPointId != null && pickupPointRepository.findByIdAndDeletedAtIsNull(pickupPointId).isEmpty()) {
            throw new UnresolvedReferenceException("Pickup point not found");
        }
        List<UUID> categories = request.categoryIds() == null
                ? List.of()
                : request.categoryIds().stream().filter(Objects::nonNull).distinct().toList();
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(request.sortBy())));
        Page<Model> models = modelRepository.findAll(
                ModelSpecifications.listed(categories, minPrice, maxPrice, request.available(), pickupPointId),
                pageable);
        List<Model> content = models.getContent();
        return GetModels.Response.from(
                models,
                availabilityAtPoint(content, pickupPointId),
                imageLinks(content));
    }

    @Transactional(readOnly = true)
    public CatalogModel.Response getModel(UUID modelId) {
        Model model = activeModel(modelId);
        return CatalogModel.Response.fromEntity(model, imageLinks(List.of(model)).get(model.getId()));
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
    public CatalogModel.Response createModel(CatalogModel.Request request) {
        String name = request.name().trim();
        if (modelRepository.existsByName(name)) {
            throw new EntityExistsException("Model name already exists");
        }
        String imageLink = normalizeImageLink(request.imageLink());
        Model model = new Model();
        apply(model, request, name);
        Model saved = modelRepository.save(model);
        attachPhoto(saved, imageLink);
        return CatalogModel.Response.fromEntity(saved, imageLinks(List.of(saved)).get(saved.getId()));
    }

    @Transactional
    public void updateModel(UUID modelId, CatalogModel.Request request) {
        String imageLink = normalizeImageLink(request.imageLink());
        Model model = activeModel(modelId);
        String name = request.name().trim();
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

    private void apply(Model model, CatalogModel.Request request, String name) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new UnresolvedReferenceException("Category not found"));
        model.setName(name);
        model.setBrand(request.brand().trim());
        model.setCategory(category);
        model.setPricePerHour(request.pricePerHour().setScale(2, RoundingMode.HALF_UP));
        model.setIsAvailable(request.isAvailable());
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
    public GetModelsInfo.Response getModelsInternal(List<UUID> modelIds) {
        if (modelIds == null || modelIds.isEmpty()) {
            return new GetModelsInfo.Response(List.of(), List.of());
        }

        List<UUID> requested = modelIds.stream().filter(Objects::nonNull).distinct().toList();
        if (requested.isEmpty()) {
            return new GetModelsInfo.Response(List.of(), List.of());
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
        Map<UUID, String> links = imageLinks(found);
        List<GetModelsInfo.Response.ModelDto> models = found.stream()
                .map(model -> GetModelsInfo.Response.ModelDto.builder()
                        .id(model.getId())
                        .itemName(model.getName())
                        .pricePerHour(model.getPricePerHour())
                        .categoryId(model.getCategory().getId())
                        .imageLink(links.get(model.getId()))
                        .build())
                .toList();
        return new GetModelsInfo.Response(models, notFound);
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
