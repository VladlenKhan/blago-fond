package ru.mirea.fund.web.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.fund.web.domain.Donation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DonationRepository extends JpaRepository<Donation, UUID>, JpaSpecificationExecutor<Donation> {
    Optional<Donation> findByCode(String code);

    @Query("select avg(d.amount) from Donation d")
    Double averageAmount();

    @Query("select d.donor.id, d.donor.fullName, count(d) from Donation d group by d.donor.id, d.donor.fullName order by d.donor.fullName, d.donor.id")
    List<Object[]> countByDonor();

    @Query("select d.status, count(d) from Donation d group by d.status")
    List<Object[]> countByStatus();
}
