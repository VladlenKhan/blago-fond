package ru.mirea.fund.web.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fund.web.dto.NoteDtos;
import ru.mirea.fund.web.security.FundPrincipal;
import ru.mirea.fund.web.service.NoteService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/donations/{donationId}/notes")
public class NoteController {
    private final NoteService notes;

    public NoteController(NoteService notes) { this.notes = notes; }

    @GetMapping
    List<NoteDtos.View> list(@PathVariable UUID donationId) { return notes.list(donationId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    NoteDtos.View create(@PathVariable UUID donationId, @Valid @RequestBody NoteDtos.Input input,
                         @AuthenticationPrincipal FundPrincipal actor) { return notes.create(donationId, input, actor); }

    @PutMapping("/{id}")
    NoteDtos.View update(@PathVariable UUID donationId, @PathVariable UUID id, @Valid @RequestBody NoteDtos.Input input,
                         @AuthenticationPrincipal FundPrincipal actor) { return notes.update(donationId, id, input, actor); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID donationId, @PathVariable UUID id, @AuthenticationPrincipal FundPrincipal actor) {
        notes.delete(donationId, id, actor);
    }
}
