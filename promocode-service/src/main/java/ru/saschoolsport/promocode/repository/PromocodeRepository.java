package ru.saschoolsport.promocode.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.saschoolsport.promocode.entity.Promocode;

import java.util.Optional;
import java.util.UUID;

public interface PromocodeRepository extends JpaRepository<Promocode, UUID> {

    Page<Promocode> findAllByDeletedAtIsNull(Pageable pageable);

    Optional<Promocode> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByCodeAndDeletedAtIsNull(String code);

    @Query("select p from Promocode p where p.code = :code and p.deletedAt is null")
    Optional<Promocode> findByCode(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Promocode p where p.code = :code and p.deletedAt is null")
    Optional<Promocode> findByCodeForUpdate(@Param("code") String code);
}
