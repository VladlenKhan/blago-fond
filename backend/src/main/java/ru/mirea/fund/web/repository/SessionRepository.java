package ru.mirea.fund.web.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.fund.web.domain.RefreshSession;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository extends JpaRepository<RefreshSession, UUID> {
    @Query("select s.user.id from RefreshSession s where s.tokenHash = :hash")
    Optional<UUID> userIdForToken(String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from RefreshSession s where s.tokenHash = :hash")
    Optional<RefreshSession> lockByToken(String hash);

    boolean existsByIdAndUser_IdAndExpiresAtAfter(UUID id, UUID userId, Instant now);

    @Modifying
    @Query("delete from RefreshSession s where s.user.id = :userId")
    void revokeForUser(UUID userId);

    @Modifying
    @Query("delete from RefreshSession s where s.expiresAt <= :now")
    void deleteExpired(Instant now);
}
