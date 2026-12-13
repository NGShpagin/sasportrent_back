package ru.saschoolsport.user.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.saschoolsport.user.entity.BalanceHistory;

import java.util.UUID;

public interface BalanceHistoryRepository extends JpaRepository<BalanceHistory, UUID> {

    Page<BalanceHistory> findAllByUser_Id(UUID userId, Pageable pageable);
}
