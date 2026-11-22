package ru.mirea.fund.web.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.fund.web.domain.Role;
import ru.mirea.fund.web.domain.UserAccount;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserAccount, UUID> {
    @Query("select u.id from UserAccount u where u.email = :email")
    Optional<UUID> idForEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id = :id")
    Optional<UserAccount> lockById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.active = true and :role member of u.roles order by u.id")
    List<UserAccount> lockActiveWithRole(Role role);
}
