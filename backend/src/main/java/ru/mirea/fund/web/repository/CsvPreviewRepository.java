package ru.mirea.fund.web.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.fund.web.domain.CsvPreview;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CsvPreviewRepository extends JpaRepository<CsvPreview, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CsvPreview> findByIdAndOwnerId(UUID id, UUID ownerId);

    @Modifying
    @Query("delete from CsvPreview p where p.expiresAt <= :now")
    void deleteExpired(Instant now);
}
