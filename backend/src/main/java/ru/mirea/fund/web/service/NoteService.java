package ru.mirea.fund.web.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fund.web.domain.DonationNote;
import ru.mirea.fund.web.domain.Role;
import ru.mirea.fund.web.dto.NoteDtos;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.repository.NoteRepository;
import ru.mirea.fund.web.repository.UserRepository;
import ru.mirea.fund.web.security.FundPrincipal;

import java.util.List;
import java.util.UUID;

@Service
public class NoteService {
    private final NoteRepository notes;
    private final DonationService donations;
    private final UserRepository users;
    private final AuditService audit;

    public NoteService(NoteRepository notes, DonationService donations, UserRepository users, AuditService audit) {
        this.notes = notes;
        this.donations = donations;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<NoteDtos.View> list(UUID donationId) {
        donations.find(donationId);
        return notes.findByDonation_IdOrderByPinnedDescCreatedAtDescIdDesc(donationId).stream()
                .map(NoteDtos.View::from).toList();
    }

    @Transactional
    public NoteDtos.View create(UUID donationId, NoteDtos.Input input, FundPrincipal actor) {
        var donation = donations.find(donationId);
        var author = users.getReferenceById(actor.id());
        var note = notes.save(new DonationNote(donation, author, input.body().trim(), input.pinned()));
        record(actor, "NOTE_CREATED", note.getId(), donationId);
        return NoteDtos.View.from(note);
    }

    @Transactional
    public NoteDtos.View update(UUID donationId, UUID noteId, NoteDtos.Input input, FundPrincipal actor) {
        var note = owned(donationId, noteId, actor);
        note.edit(input.body().trim(), input.pinned());
        record(actor, "NOTE_UPDATED", noteId, donationId);
        return NoteDtos.View.from(note);
    }

    @Transactional
    public void delete(UUID donationId, UUID noteId, FundPrincipal actor) {
        notes.delete(owned(donationId, noteId, actor));
        record(actor, "NOTE_DELETED", noteId, donationId);
    }

    private DonationNote owned(UUID donationId, UUID noteId, FundPrincipal actor) {
        DonationNote note = notes.findByIdAndDonation_Id(noteId, donationId)
                .orElseThrow(() -> ApiException.missing("Заметка не найдена"));
        if (!note.getAuthor().getId().equals(actor.id()) && !actor.roles().contains(Role.ADMIN)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Изменение доступно автору заметки или администратору");
        }
        return note;
    }

    private void record(FundPrincipal actor, String event, UUID noteId, UUID donationId) {
        audit.record(actor, event, "DONATION_NOTE", noteId, "Пожертвование " + donationId);
    }

}
