package ru.saschoolsport.promocode.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.saschoolsport.contracts.promocode.UsePromocode;
import ru.saschoolsport.promocode.client.UserServiceClient;
import ru.saschoolsport.promocode.dto.*;
import ru.saschoolsport.promocode.entity.Promocode;
import ru.saschoolsport.promocode.entity.PromocodeUsed;
import ru.saschoolsport.promocode.exception.UnresolvedReferenceException;
import ru.saschoolsport.promocode.repository.PromocodeRepository;
import ru.saschoolsport.promocode.repository.PromocodeUsedRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PromocodeService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "createdAt", "updatedAt", "code", "startDate", "endDate", "percent"
    );

    private final PromocodeRepository promocodeRepository;
    private final PromocodeUsedRepository promocodeUsedRepository;
    private final UserServiceClient userServiceClient;

    @Transactional(readOnly = true)
    public Page<Promocode> getPromocodes(GetPromocodes.Request request) {
        return promocodeRepository.findAllByDeletedAtIsNull(pageable(request));
    }

    @Transactional(readOnly = true)
    public GetPromocode.Response getPromocode(UUID promocodeId) {
        Promocode promocode = promocodeRepository.findByIdAndDeletedAtIsNull(promocodeId)
                .orElseThrow(() -> new EntityNotFoundException("Promocode not found"));
        long usedCount = promocodeUsedRepository.countByPromocode_Id(promocode.getId());
        return GetPromocode.Response.from(promocode, usedCount);
    }

    @Transactional
    public CreatePromocode.Response createPromocode(CreatePromocode.Request req) {
        if (req.startDate().isAfter(req.endDate())) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }
        String code = req.code().trim();
        if (promocodeRepository.existsByCodeAndDeletedAtIsNull(code)) {
            throw new EntityExistsException("Promocode already exists");
        }
        if (req.userId() != null && !userServiceClient.checkUserExist(req.userId())) {
            throw new UnresolvedReferenceException("User not found");
        }
        Promocode promocode = new Promocode();
        promocode.setCode(code);
        promocode.setUserId(req.userId());
        promocode.setConditions(toConditions(req.conditions()));
        promocode.setIsActive(req.isActive());
        promocode.setMaxTotalUsers(req.maxTotalUsers());
        promocode.setPercent(req.percent());
        promocode.setStartDate(req.startDate());
        promocode.setEndDate(req.endDate());
        return new CreatePromocode.Response(promocodeRepository.save(promocode).getId());
    }

    @Transactional(readOnly = true)
    public UsePromocode.Response preview(UsePromocode.Request request) {
        return quote(request, false);
    }

    @Transactional
    public UsePromocode.Response use(UsePromocode.Request request) {
        UsePromocode.Response response = quote(request, true);
        Promocode promocode = promocodeRepository.findByCodeForUpdate(request.code().trim())
                .orElseThrow(() -> new EntityNotFoundException("Promocode not found"));
        PromocodeUsed used = new PromocodeUsed();
        used.setPromocode(promocode);
        used.setUserId(request.userId());
        promocodeUsedRepository.save(used);
        return response;
    }

    private UsePromocode.Response quote(UsePromocode.Request request, boolean lock) {
        String code = request.code().trim();
        Promocode promocode = (lock
                ? promocodeRepository.findByCodeForUpdate(code)
                : promocodeRepository.findByCode(code))
                .orElseThrow(() -> new EntityNotFoundException("Promocode not found"));
        LocalDate today = LocalDate.now();
        if (!Boolean.TRUE.equals(promocode.getIsActive())) {
            throw new IllegalArgumentException("Promocode is not active");
        }
        if (today.isBefore(promocode.getStartDate()) || today.isAfter(promocode.getEndDate())) {
            throw new IllegalArgumentException("Promocode is outside its validity period");
        }
        if (promocode.getUserId() != null && !promocode.getUserId().equals(request.userId())) {
            throw new IllegalArgumentException("Promocode is personal and belongs to another user");
        }
        if (promocodeUsedRepository.existsByPromocode_IdAndUserId(promocode.getId(), request.userId())) {
            throw new EntityExistsException("Promocode is already used by this user");
        }
        if (promocode.getMaxTotalUsers() != null
                && promocodeUsedRepository.countByPromocode_Id(promocode.getId()) >= promocode.getMaxTotalUsers()) {
            throw new IllegalArgumentException("Promocode usage limit is reached");
        }

        List<UsePromocode.Response.Line> discounted = discountLines(promocode, request.lines());
        BigDecimal discountAmount = discounted.stream()
                .map(line -> line.discountAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        return new UsePromocode.Response(promocode.getId(), promocode.getPercent(), discountAmount, discounted);
    }

    @Transactional
    public void release(UUID promocodeId, UUID userId) {
        promocodeUsedRepository.deleteByPromocode_IdAndUserId(promocodeId, userId);
    }

    private List<UsePromocode.Response.Line> discountLines(Promocode promocode, List<UsePromocode.Request.Line> lines) {
        Set<UUID> modelIds = uuidSet(promocode.getConditions(), "modelIds");
        Set<UUID> categoryIds = uuidSet(promocode.getConditions(), "categoryIds");
        boolean restricted = !modelIds.isEmpty() || !categoryIds.isEmpty();
        List<UsePromocode.Request.Line> eligible = lines.stream()
                .filter(line -> applies(line, restricted, modelIds, categoryIds))
                .toList();
        if (eligible.isEmpty()) {
            throw new IllegalArgumentException("Promocode does not apply to any line");
        }
        Integer itemCount = intCondition(promocode.getConditions(), "itemCount");
        if (itemCount != null) {
            int quantity = eligible.stream().mapToInt(line -> line.quantity()).sum();
            if (quantity < itemCount) {
                throw new IllegalArgumentException("Promocode requires at least " + itemCount + " items");
            }
        }
        BigDecimal minSum = decimalCondition(promocode.getConditions(), "minSum");
        if (minSum != null) {
            BigDecimal sum = eligible.stream()
                    .map(line -> line.lineAmount())
                    .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
            if (sum.compareTo(minSum) < 0) {
                throw new IllegalArgumentException("Promocode requires a minimum amount of " + minSum.toPlainString());
            }
        }
        return eligible.stream()
                .map(line -> new UsePromocode.Response.Line(
                        line.lineId(),
                        discount(line.lineAmount(), promocode.getPercent())))
                .toList();
    }

    private static boolean applies(
            UsePromocode.Request.Line line,
            boolean restricted,
            Set<UUID> modelIds,
            Set<UUID> categoryIds) {
        if (!restricted) {
            return true;
        }
        return (line.modelId() != null && modelIds.contains(line.modelId()))
                || (line.categoryId() != null && categoryIds.contains(line.categoryId()));
    }

    private static BigDecimal discount(BigDecimal amount, int percent) {
        return amount.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private static Map<String, Object> toConditions(CreatePromocode.Request.Conditions conditions) {
        Map<String, Object> stored = new HashMap<>();
        if (conditions.itemCount() != null) {
            stored.put("itemCount", conditions.itemCount());
        }
        if (conditions.minSum() != null) {
            stored.put("minSum", conditions.minSum());
        }
        if (conditions.categoryIds() != null) {
            stored.put("categoryIds", List.of(conditions.categoryIds().toString()));
        }
        return stored;
    }

    private static Integer intCondition(Map<String, Object> conditions, String key) {
        Object value = condition(conditions, key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.valueOf(value.toString());
    }

    private static BigDecimal decimalCondition(Map<String, Object> conditions, String key) {
        Object value = condition(conditions, key);
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal amount) {
            return amount;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        return new BigDecimal(value.toString());
    }

    private static Object condition(Map<String, Object> conditions, String key) {
        if (conditions == null) {
            return null;
        }
        return conditions.get(key);
    }

    private static Set<UUID> uuidSet(Map<String, Object> conditions, String key) {
        if (conditions == null || !(conditions.get(key) instanceof Collection<?> values)) {
            return Set.of();
        }
        Set<UUID> ids = new HashSet<>();
        for (Object value : values) {
            if (value != null && !value.toString().isBlank()) {
                ids.add(UUID.fromString(value.toString()));
            }
        }
        return ids;
    }

    private Pageable pageable(GetPromocodes.Request request) {
        int page = request.page();
        int size = request.size();
        if (page < 1) {
            throw new IllegalArgumentException("page must be >= 1 (1-indexed)");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100");
        }
        Sort.Direction direction = Sort.Direction.fromOptionalString(request.sortDir())
                .orElseThrow(() -> new IllegalArgumentException("sort_dir must be 'asc' or 'desc'"));
        return PageRequest.of(page - 1, size, Sort.by(direction, resolveSortProperty(request.sortBy()), "id"));
    }

    private String resolveSortProperty(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "updatedAt";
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
}
