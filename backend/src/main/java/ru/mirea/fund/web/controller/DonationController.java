package ru.mirea.fund.web.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.fund.web.domain.CsvPreview;
import ru.mirea.fund.web.dto.CsvDtos;
import ru.mirea.fund.web.dto.DonationDtos;
import ru.mirea.fund.web.dto.PageResponse;
import ru.mirea.fund.web.filter.DonationFilter;
import ru.mirea.fund.web.filter.QueryRules;
import ru.mirea.fund.web.security.FundPrincipal;
import ru.mirea.fund.web.service.DonationCsvService;
import ru.mirea.fund.web.service.DonationService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/donations")
public class DonationController {
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "updatedAt", "amount", "code", "purpose", "status");
    private final DonationService donations;
    private final DonationCsvService csv;

    public DonationController(DonationService donations, DonationCsvService csv) {
        this.donations = donations;
        this.csv = csv;
    }

    @GetMapping
    PageResponse<DonationDtos.View> list(@Valid @ParameterObject @ModelAttribute DonationFilter filter,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return donations.list(filter, QueryRules.page(page, size, QueryRules.sort(sort, SORT_FIELDS)));
    }

    @GetMapping("/{id}")
    DonationDtos.View get(@PathVariable UUID id) { return donations.get(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DonationDtos.View create(@Valid @RequestBody DonationDtos.Input input, @AuthenticationPrincipal FundPrincipal actor) {
        return donations.create(input, actor);
    }

    @PutMapping("/{id}")
    DonationDtos.View update(@PathVariable UUID id, @Valid @RequestBody DonationDtos.Update input,
                             @AuthenticationPrincipal FundPrincipal actor) {
        return donations.update(id, input, actor);
    }

    @DeleteMapping("/{id}")
    DonationDtos.View archive(@PathVariable UUID id, @AuthenticationPrincipal FundPrincipal actor) {
        return donations.archive(id, true, actor);
    }

    @PostMapping("/{id}/restore")
    DonationDtos.View restore(@PathVariable UUID id, @AuthenticationPrincipal FundPrincipal actor) {
        return donations.archive(id, false, actor);
    }

    @DeleteMapping("/{id}/permanent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, @AuthenticationPrincipal FundPrincipal actor) { donations.delete(id, actor); }

    @PostMapping("/bulk")
    DonationDtos.BulkResult bulk(@Valid @RequestBody DonationDtos.Bulk input,
                                 @AuthenticationPrincipal FundPrincipal actor) {
        return donations.bulk(input, actor);
    }

    @PostMapping(path = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    CsvDtos.Result preview(@RequestPart("file") MultipartFile file, @RequestParam CsvPreview.Mode mode,
                           @AuthenticationPrincipal FundPrincipal actor) {
        return csv.preview(file, mode, actor);
    }

    @PostMapping("/import/apply")
    CsvDtos.Applied apply(@Valid @RequestBody CsvDtos.Apply input, @AuthenticationPrincipal FundPrincipal actor) {
        return csv.apply(input.previewId(), actor);
    }

    @GetMapping(path = "/export", produces = "text/csv")
    void export(@Valid @ParameterObject @ModelAttribute DonationFilter filter,
                @RequestParam(defaultValue = "createdAt,desc") String sort,
                @Parameter(hidden = true) HttpServletResponse response) throws IOException {
        var order = QueryRules.sort(sort, SORT_FIELDS);
        filter.spec();
        response.setContentType("text/csv");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=donations.csv");
        csv.export(filter, order, response.getWriter());
    }
}
