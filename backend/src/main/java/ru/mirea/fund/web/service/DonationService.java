package ru.mirea.fund.web.service;

import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mirea.fund.web.domain.*;
import ru.mirea.fund.web.dto.DonationDtos;
import ru.mirea.fund.web.dto.PageResponse;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.filter.DonationFilter;
import ru.mirea.fund.web.repository.DonationRepository;
import ru.mirea.fund.web.security.FundPrincipal;

import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

@Service
public class DonationService {
    private final DonationRepository donations;
    private final DonorService donors;
    private final AuditService audit;
    private final TransactionTemplate transactions;

    public DonationService(DonationRepository donations, DonorService donors, AuditService audit,
                           PlatformTransactionManager transactionManager) {
        this.donations = donations;
        this.donors = donors;
        this.audit = audit;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public PageResponse<DonationDtos.View> list(DonationFilter filter, Pageable page) {
        return PageResponse.from(donations.findAll(filter.spec(), page).map(DonationDtos.View::from));
    }

    @Transactional(readOnly = true)
    public DonationDtos.View get(UUID id) {
        return DonationDtos.View.from(find(id));
    }

    @Transactional
    public DonationDtos.View create(DonationDtos.Input input, FundPrincipal actor) {
        if (input.data().status() != DonationStatus.NEW) {
            throw ApiException.bad("Новое пожертвование должно иметь статус NEW");
        }
        return DonationDtos.View.from(insert(input, actor, "DONATION_CREATED"));
    }

    @Transactional
    public DonationDtos.View update(UUID id, DonationDtos.Update input, FundPrincipal actor) {
        Donation donation = find(id);
        if (!Objects.equals(input.version(), donation.getVersion())) {
            throw ApiException.conflict("Запись уже изменена. Обновите данные.");
        }
        edit(donation, input.data(), actor, "DONATION_UPDATED");
        donations.flush();
        return DonationDtos.View.from(donation);
    }

    @Transactional
    public DonationDtos.View archive(UUID id, boolean archived, FundPrincipal actor) {
        Donation donation = find(id);
        changeArchive(donation, archived, actor);
        donations.flush();
        return DonationDtos.View.from(donation);
    }

    @Transactional
    public void delete(UUID id, FundPrincipal actor) {
        Donation donation = find(id);
        if (!donation.isArchived()) {
            throw ApiException.conflict("Перед удалением перенесите пожертвование в архив");
        }
        audit.record(actor, "DONATION_DELETED", "DONATION", id, donation.getCode());
        donations.delete(donation);
    }

    public DonationDtos.BulkResult bulk(DonationDtos.Bulk input, FundPrincipal actor) {
        if (input.operation() == DonationDtos.Operation.SET_STATUS && input.status() == null) {
            throw ApiException.bad("Выберите новый статус");
        }
        if ((input.operation() == DonationDtos.Operation.ADD_TAG || input.operation() == DonationDtos.Operation.REMOVE_TAG)
                && input.tag() == null) {
            throw ApiException.bad("Укажите тег");
        }
        var succeeded = new ArrayList<UUID>();
        var errors = new ArrayList<DonationDtos.BulkError>();
        for (UUID id : input.ids()) {
            try {
                transactions.executeWithoutResult(transaction -> applyBulk(find(id), input, actor));
                succeeded.add(id);
            } catch (ApiException ex) {
                errors.add(new DonationDtos.BulkError(id, ex.status().value(), ex.getMessage()));
            } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
                errors.add(new DonationDtos.BulkError(id, 409, "Запись уже изменена"));
            }
        }
        return new DonationDtos.BulkResult(succeeded, errors);
    }

    private void applyBulk(Donation donation, DonationDtos.Bulk input, FundPrincipal actor) {
        switch (input.operation()) {
            case ARCHIVE -> changeArchive(donation, true, actor);
            case RESTORE -> changeArchive(donation, false, actor);
            case SET_STATUS -> {
                requireActive(donation);
                validateStatus(donation, input.status());
                donation.changeStatus(input.status());
                audit.record(actor, "DONATION_STATUS", "DONATION", donation.getId(), donation.getCode());
            }
            case ADD_TAG, REMOVE_TAG -> {
                requireActive(donation);
                var tags = donation.getTags();
                boolean add = input.operation() == DonationDtos.Operation.ADD_TAG;
                if (add && tags.size() >= 20 && !tags.contains(input.tag())) {
                    throw ApiException.bad("В пожертвовании уже 20 тегов");
                }
                donation.changeTag(input.tag(), add);
                audit.record(actor, add ? "TAG_ADDED" : "TAG_REMOVED", "DONATION", donation.getId(), donation.getCode());
            }
        }
    }

    Donation find(UUID id) {
        return donations.findById(id).orElseThrow(() -> ApiException.missing("Пожертвование не найдено"));
    }

    Donation insert(DonationDtos.Input input, FundPrincipal actor, String event) {
        Donation donation = new Donation(input.code());
        applyData(donation, input.data(), resolveDonor(null, input.data()));
        donations.save(donation);
        audit.record(actor, event, "DONATION", donation.getId(), donation.getCode());
        return donation;
    }

    void edit(Donation donation, DonationDtos.Data data, FundPrincipal actor, String event) {
        Donor donor = validateData(donation, data);
        applyData(donation, data, donor);
        audit.record(actor, event, "DONATION", donation.getId(), donation.getCode());
    }

    Donor validateData(Donation existing, DonationDtos.Data data) {
        if (existing != null) {
            requireActive(existing);
            if (existing.getStatus() == DonationStatus.COMPLETED) {
                throw ApiException.conflict("Завершенное пожертвование защищено от редактирования");
            }
            validateStatus(existing, data.status());
        }
        return resolveDonor(existing, data);
    }

    private Donor resolveDonor(Donation existing, DonationDtos.Data data) {
        if (data.purpose().trim().length() < 3) {
            throw ApiException.bad("Назначение должно содержать минимум три символа");
        }
        Donor donor = donors.find(data.donorId());
        if (!donor.isActive() && (existing == null || !existing.getDonor().getId().equals(donor.getId()))) {
            throw ApiException.bad("Выберите активного донора");
        }
        return donor;
    }

    private void applyData(Donation donation, DonationDtos.Data data, Donor donor) {
        donation.edit(donor, data.purpose().trim(), data.category(), data.status(), data.amount(),
                data.recurring(), data.tags());
    }

    private void changeArchive(Donation donation, boolean archived, FundPrincipal actor) {
        if (donation.isArchived() != archived) {
            donation.setArchived(archived);
            audit.record(actor, archived ? "DONATION_ARCHIVED" : "DONATION_RESTORED",
                    "DONATION", donation.getId(), donation.getCode());
        }
    }

    private void requireActive(Donation donation) {
        if (donation.isArchived()) {
            throw ApiException.conflict("Сначала восстановите пожертвование из архива");
        }
    }

    private void validateStatus(Donation donation, DonationStatus status) {
        if (!donation.getStatus().allows(status)) {
            throw ApiException.conflict("Переход в выбранный статус запрещен");
        }
    }
}
