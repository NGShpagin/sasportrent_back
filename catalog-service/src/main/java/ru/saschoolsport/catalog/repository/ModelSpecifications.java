package ru.saschoolsport.catalog.repository;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.catalog.entity.ModelPickupPoint;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class ModelSpecifications {

    private ModelSpecifications() {
    }

    public static Specification<Model> listed(
            Collection<UUID> categoryIds,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean available,
            UUID pickupPointId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));
            if (categoryIds != null && !categoryIds.isEmpty()) {
                predicates.add(root.get("category").get("id").in(categoryIds));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("pricePerHour"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("pricePerHour"), maxPrice));
            }
            if (available != null && pickupPointId == null) {
                predicates.add(cb.equal(root.get("isAvailable"), available));
            }
            if (pickupPointId != null && Boolean.TRUE.equals(available)) {
                predicates.add(cb.isTrue(root.get("isAvailable")));
                predicates.add(cb.exists(availableAtPoint(query.subquery(Integer.class), root, cb, pickupPointId)));
            }
            if (pickupPointId != null && Boolean.FALSE.equals(available)) {
                predicates.add(cb.or(
                        cb.isFalse(root.get("isAvailable")),
                        cb.not(cb.exists(availableAtPoint(query.subquery(Integer.class), root, cb, pickupPointId)))
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Subquery<Integer> availableAtPoint(
            Subquery<Integer> subquery,
            Root<Model> model,
            jakarta.persistence.criteria.CriteriaBuilder cb,
            UUID pickupPointId) {
        Root<ModelPickupPoint> link = subquery.from(ModelPickupPoint.class);
        subquery.select(cb.literal(1));
        subquery.where(
                cb.equal(link.get("model"), model),
                cb.equal(link.get("pickupPoint").get("id"), pickupPointId),
                cb.isTrue(link.get("isAvailable"))
        );
        return subquery;
    }
}
