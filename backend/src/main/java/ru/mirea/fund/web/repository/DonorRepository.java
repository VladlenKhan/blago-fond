package ru.mirea.fund.web.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.fund.web.domain.Donor;

import java.util.List;

public interface DonorRepository extends JpaRepository<Donor, Integer> {
    List<Donor> findAllByOrderByFullNameAscIdAsc();
}
