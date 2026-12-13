package ru.saschoolsport.catalog.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.saschoolsport.catalog.entity.Model;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModelRepository extends JpaRepository<Model, UUID> {

    Page<Model> findAllByDeletedAtIsNull(Pageable pageable);

    @Query(
            value = """
                    select distinct model from Model model
                    join fetch model.category
                    where model.deletedAt is null
                      and (:filterCategories = false or model.category.id in :categoryIds)
                      and (:minPrice is null or model.pricePerHour >= :minPrice)
                      and (:maxPrice is null or model.pricePerHour <= :maxPrice)
                      and (
                        :filterAvailable = false
                        or (:pickupPointId is null and model.isAvailable = :availableValue)
                        or (
                          :wantAvailableAtPoint = true
                          and model.isAvailable = true
                          and exists (
                            select 1 from ModelPickupPoint link
                            where link.model = model
                              and link.pickupPoint.id = :pickupPointId
                              and link.isAvailable = true
                          )
                        )
                        or (
                          :wantUnavailableAtPoint = true
                          and (
                            model.isAvailable = false
                            or not exists (
                              select 1 from ModelPickupPoint link
                              where link.model = model
                                and link.pickupPoint.id = :pickupPointId
                                and link.isAvailable = true
                            )
                          )
                        )
                      )
                    """,
            countQuery = """
                    select count(model) from Model model
                    where model.deletedAt is null
                      and (:filterCategories = false or model.category.id in :categoryIds)
                      and (:minPrice is null or model.pricePerHour >= :minPrice)
                      and (:maxPrice is null or model.pricePerHour <= :maxPrice)
                      and (
                        :filterAvailable = false
                        or (:pickupPointId is null and model.isAvailable = :availableValue)
                        or (
                          :wantAvailableAtPoint = true
                          and model.isAvailable = true
                          and exists (
                            select 1 from ModelPickupPoint link
                            where link.model = model
                              and link.pickupPoint.id = :pickupPointId
                              and link.isAvailable = true
                          )
                        )
                        or (
                          :wantUnavailableAtPoint = true
                          and (
                            model.isAvailable = false
                            or not exists (
                              select 1 from ModelPickupPoint link
                              where link.model = model
                                and link.pickupPoint.id = :pickupPointId
                                and link.isAvailable = true
                            )
                          )
                        )
                      )
                    """)
    Page<Model> findActive(
            @Param("filterCategories") boolean filterCategories,
            @Param("categoryIds") Collection<UUID> categoryIds,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("filterAvailable") boolean filterAvailable,
            @Param("availableValue") boolean availableValue,
            @Param("wantAvailableAtPoint") boolean wantAvailableAtPoint,
            @Param("wantUnavailableAtPoint") boolean wantUnavailableAtPoint,
            @Param("pickupPointId") UUID pickupPointId,
            Pageable pageable);

    Optional<Model> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, UUID id);

    @Query("""
            select model from Model model
            join fetch model.category
            where model.id in :ids
              and model.deletedAt is null
            """)
    List<Model> findActiveByIds(@Param("ids") Collection<UUID> ids);
}
