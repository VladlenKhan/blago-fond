package ru.mirea.fund.android.ui;

import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import ru.mirea.fund.android.model.FundModels.Donation;
import ru.mirea.fund.android.model.FundModels.Donor;
import ru.mirea.fund.android.model.FundModels.Note;
import ru.mirea.fund.android.ui.adapter.RecordsAdapter;
import ru.mirea.fund.android.util.CsvFiles;
import ru.mirea.fund.android.util.FundFormat;
import ru.mirea.fund.android.util.Validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static ru.mirea.fund.android.util.FundFormat.*;

final class DonationScreens {
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;
    private static final int NUMBER = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
    private static final Map<String, String> ARCHIVE = choices("ACTIVE", "Активные", "ARCHIVED", "Архив", "ALL", "Все записи");
    private static final Map<String, String> SORT = choices("createdAt,desc", "Сначала новые", "createdAt,asc", "Сначала старые",
            "amount,desc", "По убыванию суммы", "amount,asc", "По возрастанию суммы", "code,asc", "По коду",
            "purpose,asc", "По назначению", "status,asc", "По статусу");
    private final MainActivity ui;
    private final Set<String> selected = new LinkedHashSet<>();
    private final Map<String, String> filters = new LinkedHashMap<>();
    private final ActivityResultLauncher<String[]> importPicker;
    private final ActivityResultLauncher<String> exportPicker;
    private Map<String, String> exportFilters;
    private String importMode;
    private int page;

    DonationScreens(MainActivity ui) {
        this.ui = ui;
        importPicker = ui.registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::preview);
        exportPicker = ui.registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), this::saveCsv);
    }

    void reset() {
        page = 0;
        filters.clear();
        selected.clear();
        exportFilters = null;
        importMode = null;
    }

    void list() {
        MainActivity.Listing list = ui.listing("Пожертвования", ui::home, this::list);
        var search = Fields.input(ui, list.controls, "Код, назначение или донор", filters.get("q"), TEXT, 150);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        Runnable find = () -> {
            ui.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
            setFilter("q", Fields.value(search));
            resetPage();
        };
        search.setOnEditorActionListener((view, action, key) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            find.run();
            return true;
        });
        var primary = ui.row(list.controls);
        ui.rowButton(primary, "Найти", find);
        ui.rowButton(primary, "Фильтры", this::filters);
        ui.rowButton(primary, "CSV", this::csvMenu);
        if (ui.user().editor()) {
            var controls = ui.row(list.controls);
            ui.rowButton(controls, "Создать", () -> edit(null));
            var bulk = ui.rowButton(controls, bulkLabel(), this::bulk);
            bulk.setEnabled(!selected.isEmpty());
            load(list, () -> {
                bulk.setText(bulkLabel());
                bulk.setEnabled(!selected.isEmpty());
            });
        } else {
            load(list, () -> {});
        }
    }

    private void load(MainActivity.Listing list, Runnable updateSelection) {
        Map<String, String> query = new LinkedHashMap<>(filters);
        query.put("page", String.valueOf(page));
        query.put("size", "10");
        ui.request(() -> ui.client.call(ui.client.api.donations(query)), result -> {
            if (page > 0 && result.content.isEmpty() && page >= result.totalPages) {
                page = Math.max(0, result.totalPages - 1);
                list();
                return;
            }
            List<RecordsAdapter.Row> rows = new ArrayList<>();
            for (Donation item : result.content) {
                RecordsAdapter.Selection selection = ui.user().editor() ? new RecordsAdapter.Selection() {
                    @Override public boolean checked() { return selected.contains(item.id); }

                    @Override public boolean change(boolean checked) {
                        if (checked && selected.size() >= 100 && !selected.contains(item.id)) {
                            ui.toast("Для операции можно выбрать до 100 записей");
                            return false;
                        }
                        if (checked) selected.add(item.id);
                        else selected.remove(item.id);
                        updateSelection.run();
                        return true;
                    }
                } : null;
                rows.add(new RecordsAdapter.Row(item.purpose, item.code + " · " + money(item.amount)
                        + "\n" + item.donorName + " · " + status(item.status)
                        + (item.archived ? " · Архив" : ""), () -> detail(item.id), selection));
            }
            list.rows(rows, "Пожертвования не найдены");
            list.page(result, next -> { page = next; list(); });
        }, list::failure);
    }

    private String bulkLabel() {
        return selected.isEmpty() ? "Массовое действие" : "Выбрано " + selected.size();
    }

    private void setFilter(String name, String raw) {
        String value = raw.trim();
        if (value.isEmpty()) filters.remove(name);
        else filters.put(name, value);
    }

    private void resetPage() {
        selected.clear();
        page = 0;
        list();
    }

    private void filters() {
        ui.request(() -> ui.client.call(ui.client.api.donors()), donors -> {
            Fields fields = new Fields(ui);
            var donor = fields.choice("Донор", any(donorChoices(donors, null, false)), filters.get("donorId"));
            var category = fields.choice("Категория", any(CATEGORIES), filters.get("category"));
            var state = fields.choice("Статус", any(STATUSES), filters.get("status"));
            var recurring = fields.choice("Регулярность", any(choices("true", "Регулярные", "false", "Разовые")), filters.get("recurring"));
            var priority = fields.choice("Приоритет", any(PRIORITIES), filters.get("priority"));
            var archive = fields.choice("Архив", ARCHIVE, filters.get("archive"));
            var sort = fields.choice("Сортировка", SORT, filters.get("sort"));
            var tag = fields.input("Тег", filters.get("tag"), TEXT, 32);
            var compare = fields.choice("Сравнение суммы", choices("EQ", "Равно", "GT", "Больше", "GTE", "Не меньше",
                    "LT", "Меньше", "LTE", "Не больше"), filters.get("amountOp"));
            var amount = fields.input("Сумма, ₽", filters.get("amount"), NUMBER, 12);
            fields.body.addView(ui.button("Сбросить фильтры", () -> { reset(); list(); }));
            fields.open("Фильтры пожертвований", "Применить", dialog -> {
                String amountValue = Fields.value(amount).trim();
                String checkedAmount = amountValue.isEmpty() ? "" : Validation.amount(amountValue, true).toPlainString();
                String tagValue = Fields.value(tag).trim();
                if (!tagValue.isEmpty()) tagValue = Validation.tag(tagValue);
                setFilter("donorId", donor.value());
                setFilter("category", category.value());
                setFilter("status", state.value());
                setFilter("recurring", recurring.value());
                setFilter("priority", priority.value());
                setFilter("archive", archive.value());
                setFilter("sort", sort.value());
                setFilter("tag", tagValue);
                setFilter("amount", checkedAmount);
                setFilter("amountOp", checkedAmount.isEmpty() ? "" : compare.value());
                dialog.dismiss();
                resetPage();
            });
        });
    }

    private Map<String, String> donorChoices(List<Donor> donors, Donation existing, boolean activeOnly) {
        Map<String, String> choices = new LinkedHashMap<>();
        for (Donor donor : donors) {
            if (!activeOnly || donor.active || existing != null && existing.donorId == donor.id) {
                choices.put(String.valueOf(donor.id), donor.fullName + (donor.active ? "" : " · отключен"));
            }
        }
        return choices;
    }

    private void detail(String id) {
        LinearLayout body = ui.scroll("Пожертвование", this::list, true);
        ui.request(() -> {
            Donation donation = ui.client.call(ui.client.api.donation(id));
            List<Note> notes = ui.client.call(ui.client.api.notes(id));
            return new Detail(donation, notes);
        }, result -> {
            Donation item = result.donation;
            body.addView(ui.text(item.code + (item.archived ? " · В архиве" : ""), 14, false));
            body.addView(ui.text(item.purpose, 26, true));
            body.addView(ui.text(money(item.amount), 25, true));
            field(body, "Донор", item.donorName);
            field(body, "Категория", label(CATEGORIES, item.category));
            field(body, "Статус и приоритет", status(item.status) + " · " + label(PRIORITIES, item.priority));
            field(body, "Регулярность", item.recurring ? "Регулярное" : "Разовое");
            field(body, "Теги", item.tags.isEmpty() ? "—" : String.join(", ", item.tags));
            field(body, "Создано", timestamp(item.createdAt));
            field(body, "Изменено", timestamp(item.updatedAt) + " · версия " + item.version);

            if (ui.user().editor()) {
                if (!item.archived && !"COMPLETED".equals(item.status)) {
                    body.addView(ui.button("Редактировать", () -> edit(item)));
                }
                body.addView(ui.button(item.archived ? "Восстановить" : "В архив", () ->
                        ui.request(() -> ui.client.call(item.archived ? ui.client.api.restore(id) : ui.client.api.archive(id)),
                                updated -> { selected.remove(id); detail(updated.id); })));
                if (item.archived && ui.user().admin()) {
                    body.addView(ui.button("Удалить окончательно", () ->
                            ui.confirm("Удаление пожертвования", "Карточка и ее заметки будут удалены окончательно.",
                                    dialog -> ui.action(dialog, () -> ui.client.call(ui.client.api.deleteDonation(id)),
                                            ignored -> { selected.remove(id); list(); }))));
                }
            }

            body.addView(ui.text("Заметки", 21, true));
            if (ui.user().editor()) body.addView(ui.button("Добавить заметку", () -> noteForm(item.id, null)));
            if (result.notes.isEmpty()) body.addView(ui.text("Заметок пока нет", 14, false));
            for (Note note : result.notes) {
                body.addView(ui.text((note.pinned ? "Закреплена · " : "") + note.author
                        + " · " + timestamp(note.createdAt), 14, true));
                body.addView(ui.text(note.body, 16, false));
                if (ui.user().editor() && (ui.user().admin() || ui.user().id.equals(note.authorId))) {
                    var actions = ui.row(body);
                    ui.rowButton(actions, "Изменить", () -> noteForm(id, note));
                    ui.rowButton(actions, "Удалить", () -> ui.confirm("Удаление заметки", "Удалить заметку из истории?",
                            dialog -> ui.action(dialog, () -> ui.client.call(ui.client.api.deleteNote(id, note.id)),
                                    ignored -> detail(id))));
                }
            }
        });
    }

    private void field(LinearLayout body, String label, String value) {
        body.addView(ui.text(label, 13, false));
        body.addView(ui.text(value, 16, true));
    }

    private void edit(Donation existing) {
        ui.request(() -> ui.client.call(ui.client.api.donors()), donors -> {
            var available = donorChoices(donors, existing, true);
            if (available.isEmpty()) {
                ui.message("Для создания пожертвования нужен активный донор");
                return;
            }
            Fields fields = new Fields(ui);
            String suggested = "DON-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
            var code = fields.input("Внешний код", existing == null ? suggested : existing.code, TEXT, 40);
            code.setEnabled(existing == null);
            var purpose = fields.input("Назначение", existing == null ? "" : existing.purpose, TEXT, 150);
            var donor = fields.choice("Донор", available, existing == null ? null : String.valueOf(existing.donorId));
            var category = fields.choice("Категория", CATEGORIES, existing == null ? "MEDICINE" : existing.category);
            var status = fields.choice("Статус", allowedStatuses(existing), existing == null ? "NEW" : existing.status);
            var amount = fields.input("Сумма, ₽", existing == null ? "" : existing.amount.toPlainString(), NUMBER, 12);
            var recurring = fields.check("Регулярное пожертвование", existing != null && existing.recurring);
            var tags = fields.input("Теги через запятую", existing == null ? "" : String.join(", ", existing.tags), TEXT, 700);
            fields.open(existing == null ? "Новое пожертвование" : "Редактирование", "Сохранить", dialog -> {
                String externalCode = Fields.value(code).trim();
                if (!Validation.code(externalCode)) throw new IllegalArgumentException("Проверьте внешний код пожертвования");
                Map<String, Object> data = Map.of("donorId", Integer.parseInt(donor.value()),
                        "purpose", Validation.required(Fields.value(purpose), 3, 150, "Назначение"),
                        "category", category.value(), "status", status.value(),
                        "amount", Validation.amount(Fields.value(amount), false),
                        "recurring", recurring.isChecked(), "tags", Validation.tags(Fields.value(tags)));
                ui.action(dialog, () -> existing == null
                        ? ui.client.call(ui.client.api.createDonation(Map.of("code", externalCode, "data", data)))
                        : ui.client.call(ui.client.api.editDonation(existing.id, Map.of("version", existing.version, "data", data))),
                        saved -> detail(saved.id));
            });
        });
    }

    private Map<String, String> allowedStatuses(Donation item) {
        if (item == null) return choices("NEW", status("NEW"));
        Map<String, String> result = choices(item.status, status(item.status));
        if ("NEW".equals(item.status)) result.put("CONFIRMED", status("CONFIRMED"));
        if ("CONFIRMED".equals(item.status)) result.put("COMPLETED", status("COMPLETED"));
        if ("NEW".equals(item.status) || "CONFIRMED".equals(item.status)) {
            result.put("CANCELLED", status("CANCELLED"));
        }
        return result;
    }

    private void noteForm(String id, Note note) {
        Fields fields = new Fields(ui);
        var text = fields.input("Текст заметки", note == null ? "" : note.body, TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 2000);
        text.setMinLines(3);
        var pinned = fields.check("Закрепить заметку", note != null && note.pinned);
        fields.open(note == null ? "Новая заметка" : "Редактирование заметки", "Сохранить", dialog -> {
            Map<String, Object> data = Map.of("body", Validation.required(Fields.value(text), 1, 2000, "Заметка"),
                    "pinned", pinned.isChecked());
            ui.action(dialog, () -> ui.client.call(note == null ? ui.client.api.createNote(id, data)
                    : ui.client.api.editNote(id, note.id, data)), ignored -> detail(id));
        });
    }

    private void bulk() {
        Fields fields = new Fields(ui);
        fields.body.addView(ui.text("Выбрано записей · " + selected.size(), 15, true));
        fields.body.addView(ui.button("Снять выбор", () -> { selected.clear(); list(); }));
        var operation = fields.choice("Операция", choices("ARCHIVE", "В архив", "RESTORE", "Восстановить",
                "SET_STATUS", "Изменить статус", "ADD_TAG", "Добавить тег", "REMOVE_TAG", "Удалить тег"), "ARCHIVE");
        var status = fields.choice("Новый статус", STATUSES, "CONFIRMED");
        var tag = fields.input("Тег", "", TEXT, 32);
        View tagLayout = (View) tag.getParent().getParent();
        status.visible(false);
        tagLayout.setVisibility(View.GONE);
        operation.spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                status.visible(operation.value().equals("SET_STATUS"));
                tagLayout.setVisibility(operation.value().endsWith("_TAG") ? View.VISIBLE : View.GONE);
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        fields.open("Массовое действие", "Применить", dialog -> {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ids", new ArrayList<>(selected));
            request.put("operation", operation.value());
            if (operation.value().equals("SET_STATUS")) request.put("status", status.value());
            if (operation.value().endsWith("_TAG")) request.put("tag", Validation.tag(Fields.value(tag)));
            ui.action(dialog, () -> ui.client.call(ui.client.api.bulk(request)), result -> {
                selected.clear();
                list();
                StringBuilder details = new StringBuilder("Успешно · ").append(result.succeeded.size())
                        .append(" · Ошибок · ").append(result.errors.size());
                result.errors.forEach(error -> details.append("\n").append(error.id).append(" — ").append(error.message));
                ui.message(details.toString());
            });
        });
    }

    private void csvMenu() {
        if (!ui.user().editor()) {
            chooseExport();
            return;
        }
        AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(ui).setTitle("CSV")
                .setItems(new String[] { "Экспорт по текущим фильтрам", "Импорт пожертвований" },
                        (selection, position) -> {
                            if (position == 0) chooseExport();
                            else chooseImport();
                        }).show();
        ui.track(dialog);
    }

    private void chooseExport() {
        exportFilters = new LinkedHashMap<>(filters);
        exportPicker.launch("donations.csv");
    }

    private void chooseImport() {
        Fields fields = new Fields(ui);
        var mode = fields.choice("Режим импорта", choices("INSERT_ONLY", "Только новые записи",
                "UPSERT", "Добавить или обновить по коду"), "INSERT_ONLY");
        fields.open("Импорт CSV", "Выбрать файл", dialog -> {
            importMode = mode.value();
            dialog.dismiss();
            importPicker.launch(new String[] { "text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel", "application/octet-stream" });
        });
    }

    private void saveCsv(Uri file) {
        Map<String, String> query = exportFilters;
        exportFilters = null;
        if (file == null || query == null || ui.user() == null) return;
        ui.request(() -> {
            CsvFiles.save(ui.getContentResolver(), file, ui.client.call(ui.client.api.export(query)));
            return null;
        }, ignored -> ui.toast("CSV сохранен"));
    }

    private void preview(Uri file) {
        String mode = importMode;
        importMode = null;
        if (file == null || mode == null || ui.user() == null || !ui.user().editor()) return;
        ui.request(() -> ui.client.call(ui.client.api.preview(mode, CsvFiles.upload(ui.getContentResolver(), file))), result -> {
            StringBuilder details = new StringBuilder("Корректных строк · ").append(result.validRows)
                    .append("\nОшибок · ").append(result.invalidRows);
            result.errors.forEach(error -> details.append("\nСтрока ").append(error.row).append(" — ").append(error.message));
            if (result.previewId == null || result.invalidRows != 0) {
                ui.message(details.toString());
                return;
            }
            ui.confirm("Применить импорт CSV?", details.toString(), dialog ->
                    ui.action(dialog, () -> ui.client.call(ui.client.api.apply(Map.of("previewId", result.previewId))),
                            applied -> {
                                page = 0;
                                list();
                                ui.message("Добавлено · " + applied.inserted + "\nОбновлено · " + applied.updated);
                            }));
        });
    }

    private static final class Detail {
        final Donation donation;
        final List<Note> notes;

        Detail(Donation donation, List<Note> notes) {
            this.donation = donation;
            this.notes = notes;
        }
    }
}
