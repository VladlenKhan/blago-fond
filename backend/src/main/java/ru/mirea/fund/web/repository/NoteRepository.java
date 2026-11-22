package ru.mirea.fund.web.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.fund.web.domain.DonationNote;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NoteRepository extends JpaRepository<DonationNote, UUID> {
    @EntityGraph(attributePaths = "author")
    List<DonationNote> findByDonation_IdOrderByPinnedDescCreatedAtDescIdDesc(UUID donationId);

    Optional<DonationNote> findByIdAndDonation_Id(UUID id, UUID donationId);
}
