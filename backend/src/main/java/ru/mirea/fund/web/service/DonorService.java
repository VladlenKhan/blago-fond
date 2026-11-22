package ru.mirea.fund.web.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fund.web.domain.Donor;
import ru.mirea.fund.web.dto.DonorDtos;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.repository.DonorRepository;
import ru.mirea.fund.web.security.FundPrincipal;

import java.util.List;

@Service
public class DonorService {
    private final DonorRepository donors;
    private final AuditService audit;

    public DonorService(DonorRepository donors, AuditService audit) {
        this.donors = donors;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<DonorDtos.View> list(boolean activeOnly) {
        return donors.findAllByOrderByFullNameAscIdAsc().stream()
                .filter(donor -> !activeOnly || donor.isActive()).map(DonorDtos.View::from).toList();
    }

    @Transactional
    public DonorDtos.View create(DonorDtos.Input input, FundPrincipal actor) {
        Donor donor = new Donor();
        edit(donor, input);
        donors.saveAndFlush(donor);
        audit.record(actor, "DONOR_CREATED", "DONOR", donor.getUuid(), "Донор №" + donor.getId());
        return DonorDtos.View.from(donor);
    }

    @Transactional
    public DonorDtos.View update(int id, DonorDtos.Input input, FundPrincipal actor) {
        Donor donor = find(id);
        edit(donor, input);
        audit.record(actor, "DONOR_UPDATED", "DONOR", donor.getUuid(), "Донор №" + id);
        return DonorDtos.View.from(donor);
    }

    Donor find(int id) {
        return donors.findById(id).orElseThrow(() -> ApiException.missing("Донор не найден"));
    }

    private void edit(Donor donor, DonorDtos.Input input) {
        String name = input.fullName().trim();
        if (name.length() < 3) {
            throw ApiException.bad("Имя донора должно содержать минимум три символа");
        }
        donor.edit(name, AuthService.normalize(input.email()), input.phone().trim(), input.city().trim(), input.active());
    }
}
