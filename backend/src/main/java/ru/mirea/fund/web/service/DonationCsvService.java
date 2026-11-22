package ru.mirea.fund.web.service;

import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.fund.web.domain.*;
import ru.mirea.fund.web.dto.CsvDtos;
import ru.mirea.fund.web.dto.DonationDtos;
import ru.mirea.fund.web.error.ApiException;
import ru.mirea.fund.web.filter.DonationFilter;
import ru.mirea.fund.web.repository.CsvPreviewRepository;
import ru.mirea.fund.web.repository.DonationRepository;
import ru.mirea.fund.web.security.FundPrincipal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DonationCsvService {
    private static final List<String> HEADER = List.of("code", "donorId", "purpose", "category",
            "status", "amount", "recurring", "tags");
    private static final CSVFormat INPUT = CSVFormat.RFC4180.builder().setHeader()
            .setSkipHeaderRecord(true).setIgnoreEmptyLines(true).get();
    private static final CSVFormat OUTPUT = CSVFormat.RFC4180.builder().setHeader(HEADER.toArray(String[]::new)).get();
    private static final int MAX_ROWS = 1000;

    private final DonationRepository donations;
    private final DonationService service;
    private final CsvPreviewRepository previews;
    private final Validator validator;
    private final AuditService audit;

    public DonationCsvService(DonationRepository donations, DonationService service, CsvPreviewRepository previews,
                              Validator validator, AuditService audit) {
        this.donations = donations;
        this.service = service;
        this.previews = previews;
        this.validator = validator;
        this.audit = audit;
    }

    @Transactional
    public CsvDtos.Result preview(MultipartFile file, CsvPreview.Mode mode, FundPrincipal actor) {
        String contents;
        try {
            contents = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString();
        } catch (IOException ex) {
            throw ApiException.bad("Не удалось прочитать CSV в кодировке UTF-8");
        }
        if (contents.startsWith("\uFEFF")) {
            contents = contents.substring(1);
        }
        if (contents.indexOf('\0') >= 0) {
            throw ApiException.bad("CSV содержит недопустимые нулевые символы");
        }
        Checked csv = check(contents, mode);
        CsvPreview preview = null;
        if (!csv.rows().isEmpty() && csv.errors().isEmpty()) {
            preview = previews.save(new CsvPreview(actor.id(), mode, contents, Instant.now().plus(Duration.ofMinutes(15))));
        }
        return new CsvDtos.Result(preview == null ? null : preview.getId(), preview == null ? null : preview.getExpiresAt(),
                csv.rows().size(), csv.errors().size(), csv.errors());
    }

    @Transactional
    public CsvDtos.Applied apply(UUID previewId, FundPrincipal actor) {
        CsvPreview preview = previews.findByIdAndOwnerId(previewId, actor.id())
                .filter(candidate -> candidate.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> ApiException.missing("Проверка CSV истекла или не найдена"));
        Checked checked = check(preview.getContents(), preview.getMode());
        if (!checked.errors().isEmpty()) {
            throw ApiException.conflict("Записи изменились после проверки. Проверьте CSV повторно.");
        }
        int inserted = 0;
        int updated = 0;
        for (Row row : checked.rows()) {
            if (row.existing() == null) {
                service.insert(row.input(), actor, "DONATION_IMPORTED");
                inserted++;
            } else {
                service.edit(row.existing(), row.input().data(), actor, "DONATION_IMPORT_UPDATED");
                updated++;
            }
        }
        donations.flush();
        previews.delete(preview);
        audit.record(actor, "CSV_IMPORTED", "CSV_PREVIEW", previewId, "Добавлено " + inserted + ", обновлено " + updated);
        return new CsvDtos.Applied(inserted, updated);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void export(DonationFilter filter, Sort sort, Writer writer) throws IOException {
        var spec = filter.spec();
        try (var printer = new CSVPrinter(writer, OUTPUT)) {
            PageRequest page = PageRequest.of(0, 250, sort);
            while (true) {
                PageRequest current = page;
                var batch = donations.findBy(spec, query -> query.slice(current));
                printPage(printer, batch.getContent());
                if (!batch.hasNext()) {
                    break;
                }
                page = page.next();
            }
        }
    }

    private void printPage(CSVPrinter printer, List<Donation> records) throws IOException {
        for (Donation donation : records) {
            printer.printRecord(donation.getCode(), donation.getDonor().getId(), escapeCell(donation.getPurpose()),
                    donation.getCategory(), donation.getStatus(), donation.getAmount().toPlainString(),
                    donation.isRecurring(), String.join("|", new TreeSet<>(donation.getTags())));
        }
    }

    private Checked check(String contents, CsvPreview.Mode mode) {
        var rows = new ArrayList<Row>();
        var errors = new ArrayList<CsvDtos.RowError>();
        var codes = new HashSet<String>();
        try (CSVParser parser = CSVParser.parse(contents, INPUT)) {
            if (!HEADER.equals(parser.getHeaderNames())) {
                throw ApiException.bad("Ожидаются колонки: " + String.join(",", HEADER));
            }
            for (CSVRecord record : parser) {
                long row = record.getRecordNumber() + 1;
                if (row > MAX_ROWS + 1) {
                    throw ApiException.bad("CSV должен содержать до " + MAX_ROWS + " строк данных");
                }
                try {
                    DonationDtos.Input input = read(record);
                    if (!codes.add(input.code())) {
                        throw ApiException.bad("Код повторяется в файле");
                    }
                    Donation existing = donations.findByCode(input.code()).orElse(null);
                    if (existing != null && mode == CsvPreview.Mode.INSERT_ONLY) {
                        throw ApiException.conflict("Пожертвование с таким кодом уже существует");
                    }
                    service.validateData(existing, input.data());
                    rows.add(new Row(input, existing));
                } catch (ApiException ex) {
                    errors.add(new CsvDtos.RowError(row, ex.getMessage()));
                } catch (IllegalArgumentException ex) {
                    errors.add(new CsvDtos.RowError(row, "Неверный формат колонок, номера донора, суммы, категории или статуса"));
                }
            }
        } catch (IOException | IllegalArgumentException | UncheckedIOException ex) {
            throw ApiException.bad("Некорректная структура CSV");
        }
        if (rows.isEmpty() && errors.isEmpty()) {
            throw ApiException.bad("CSV не содержит строк данных");
        }
        return new Checked(rows, errors);
    }

    private DonationDtos.Input read(CSVRecord record) {
        if (!record.isConsistent()) {
            throw ApiException.bad("Неверное количество колонок");
        }
        String recurring = record.get("recurring").trim();
        if (!Set.of("true", "false").contains(recurring)) {
            throw ApiException.bad("В recurring укажите true или false");
        }
        String rawTags = record.get("tags").trim();
        Set<String> tags = rawTags.isEmpty() ? Set.of() : new HashSet<>(Arrays.asList(rawTags.split("\\|", -1)));
        String amount = record.get("amount").trim();
        if (!amount.matches("[0-9]{1,7}(\\.[0-9]{1,2})?")) {
            throw ApiException.bad("Укажите сумму числом с точкой и не более чем двумя десятичными знаками");
        }
        var data = new DonationDtos.Data(Integer.valueOf(record.get("donorId").trim()), unescapeCell(record.get("purpose")),
                DonationCategory.valueOf(record.get("category").trim()), DonationStatus.valueOf(record.get("status").trim()),
                new BigDecimal(amount), Boolean.valueOf(recurring), tags);
        var input = new DonationDtos.Input(record.get("code").trim(), data);
        var violations = validator.validate(input);
        if (!violations.isEmpty()) {
            throw ApiException.bad(violations.stream().map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted().collect(Collectors.joining(", ")));
        }
        return input;
    }

    private static String escapeCell(String cell) {
        return startsFormula(cell) || cell.startsWith("'") ? "'" + cell : cell;
    }

    private static String unescapeCell(String cell) {
        if (cell.startsWith("'") && (cell.startsWith("''") || startsFormula(cell.substring(1)))) {
            return cell.substring(1);
        }
        return cell;
    }

    private static boolean startsFormula(String cell) {
        String stripped = cell.stripLeading();
        return !stripped.isEmpty() && "=+-@＝＋－＠".indexOf(stripped.charAt(0)) >= 0;
    }

    private record Row(DonationDtos.Input input, Donation existing) {}
    private record Checked(List<Row> rows, List<CsvDtos.RowError> errors) {}
}
