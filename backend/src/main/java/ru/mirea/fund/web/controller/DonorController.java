package ru.mirea.fund.web.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fund.web.dto.DonorDtos;
import ru.mirea.fund.web.security.FundPrincipal;
import ru.mirea.fund.web.service.DonorService;

import java.util.List;

@RestController
@RequestMapping("/api/donors")
public class DonorController {
    private final DonorService donors;

    public DonorController(DonorService donors) { this.donors = donors; }

    @GetMapping
    List<DonorDtos.View> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return donors.list(activeOnly);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DonorDtos.View create(@Valid @RequestBody DonorDtos.Input input, @AuthenticationPrincipal FundPrincipal actor) {
        return donors.create(input, actor);
    }

    @PutMapping("/{id}")
    DonorDtos.View update(@PathVariable int id, @Valid @RequestBody DonorDtos.Input input,
                          @AuthenticationPrincipal FundPrincipal actor) {
        return donors.update(id, input, actor);
    }
}
