package ru.mirea.fund.android.ui;

import android.text.InputType;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import ru.mirea.fund.android.model.FundModels.Audit;
import ru.mirea.fund.android.model.FundModels.Donor;
import ru.mirea.fund.android.model.FundModels.ProvisionedUser;
import ru.mirea.fund.android.model.FundModels.User;
import ru.mirea.fund.android.ui.adapter.RecordsAdapter;
import ru.mirea.fund.android.util.Validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static ru.mirea.fund.android.util.FundFormat.*;

final class DirectoryScreens {
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;
    private static final int EMAIL = TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
    private final MainActivity ui;
    private String auditQuery = "";
    private String auditSort = "occurredAt,desc";

    DirectoryScreens(MainActivity ui) { this.ui = ui; }

    void reset() {
        auditQuery = "";
        auditSort = "occurredAt,desc";
    }

    void analytics() {
        LinearLayout body = ui.scroll("Аналитика", ui::home, true);
        ui.request(() -> ui.client.call(ui.client.api.summary()), summary -> {
            body.addView(ui.text("Пожертвования фонда", 24, true));
            var stats = choices("Всего", Long.toString(summary.total), "Активные", Long.toString(summary.active),
                    "В архиве", Long.toString(summary.archived), "Регулярные", Long.toString(summary.recurring),
                    "Средняя сумма", money(summary.averageAmount));
            stats.forEach((name, value) -> {
                LinearLayout line = ui.row(body);
                var title = ui.text(name, 16, false);
                line.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
                line.addView(ui.text(value, 18, true));
            });
            Map<String, Long> statuses = new LinkedHashMap<>();
            STATUSES.forEach((code, title) -> statuses.put(title, summary.byStatus.getOrDefault(code, 0L)));
            section(body, "По статусу", statuses, summary.total);
            Map<String, Long> priorities = new LinkedHashMap<>();
            PRIORITIES.forEach((code, title) -> priorities.put(title, summary.byPriority.getOrDefault(code, 0L)));
            section(body, "По приоритету", priorities, summary.total);
            body.addView(ui.text("По донору", 21, true));
            if (summary.byDonor.isEmpty()) body.addView(ui.text("Нет данных", 14, false));
            summary.byDonor.forEach(donor -> bar(body, donor.name, donor.count, summary.total));
        });
    }

    private void section(LinearLayout body, String title, Map<String, Long> values, long total) {
        body.addView(ui.text(title, 21, true));
        values.forEach((name, count) -> bar(body, name, count, total));
    }

    private void bar(LinearLayout body, String title, long count, long total) {
        body.addView(ui.text(title + " · " + count, 14, false));
        ProgressBar bar = new ProgressBar(ui, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgress(total == 0 ? 0 : (int) (count * 1000.0 / total));
        bar.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        body.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(8)));
    }

    void donors() {
        MainActivity.Listing list = ui.listing("Доноры", ui::home, this::donors);
        if (ui.user().admin()) {
            list.controls.addView(ui.button("Добавить донора", () -> donorForm(null)));
        }
        ui.request(() -> ui.client.call(ui.client.api.donors()), donors -> list.rows(donors.stream()
                .map(item -> new RecordsAdapter.Row(item.fullName,
                        item.city + " · " + (item.active ? "Активен" : "Отключен") + "\n" + item.email,
                        () -> donorCard(item), null)).collect(Collectors.toList()), "В справочнике пока нет доноров"),
                list::failure);
    }

    private void donorCard(Donor donor) {
        LinearLayout body = ui.scroll("Карточка донора", this::donors, true);
        body.addView(ui.text(donor.fullName, 25, true));
        body.addView(ui.text(donor.city + "\n" + donor.email + "\n" + donor.phone, 16, false));
        body.addView(ui.text("Регистрация · " + donor.registeredAt, 15, false));
        body.addView(ui.text(donor.active ? "Активен" : "Отключен", 16, true));
        if (ui.user().admin()) body.addView(ui.button("Редактировать", () -> donorForm(donor)));
    }

    private void donorForm(Donor donor) {
        Fields fields = new Fields(ui);
        var name = fields.input("ФИО", donor == null ? "" : donor.fullName, TEXT, 100);
        var email = fields.input("Электронная почта", donor == null ? "" : donor.email, EMAIL, 100);
        var phone = fields.input("Телефон", donor == null ? "" : donor.phone, InputType.TYPE_CLASS_PHONE, 20);
        var city = fields.input("Город", donor == null ? "" : donor.city, TEXT, 50);
        var active = fields.check("Активный донор", donor == null || donor.active);
        fields.open(donor == null ? "Новый донор" : "Редактирование донора", "Сохранить", dialog -> {
            String phoneNumber = Fields.value(phone).trim();
            if (!phoneNumber.matches("[+0-9][0-9\\s()+-]{4,19}")) {
                throw new IllegalArgumentException("Проверьте номер телефона");
            }
            Map<String, Object> input = Map.of("fullName", Validation.required(Fields.value(name), 3, 100, "ФИО"),
                    "email", email(Fields.value(email)), "phone", phoneNumber,
                    "city", Validation.required(Fields.value(city), 1, 50, "Город"), "active", active.isChecked());
            ui.action(dialog, () -> ui.client.call(donor == null ? ui.client.api.createDonor(input)
                    : ui.client.api.editDonor(donor.id, input)), this::donorCard);
        });
    }

    void users(int page) {
        if (!requireAdmin()) return;
        MainActivity.Listing list = ui.listing("Пользователи", ui::home, () -> users(page));
        list.controls.addView(ui.button("Создать пользователя", () -> userForm(null, page)));
        ui.request(() -> ui.client.call(ui.client.api.users(page, 10)), result -> {
            list.rows(result.content.stream().map(account -> new RecordsAdapter.Row(account.name,
                    account.email + " · " + (account.active ? "Активен" : "Отключен") + "\n" + roles(account),
                    () -> userCard(account, page), null)).collect(Collectors.toList()), "Пользователи не найдены");
            list.page(result, this::users);
        }, list::failure);
    }

    private void userCard(User account, int page) {
        if (!requireAdmin()) return;
        LinearLayout body = ui.scroll("Учетная запись", () -> users(page), true);
        body.addView(ui.text(account.name, 24, true));
        body.addView(ui.text(account.email + "\n" + roles(account), 16, false));
        body.addView(ui.text((account.active ? "Активна" : "Отключена")
                + (account.mustChangePassword ? " · требуется смена пароля" : ""), 16, true));
        body.addView(ui.button("Редактировать", () -> userForm(account, page)));
        body.addView(ui.button("Сбросить пароль", () ->
                ui.confirm("Сброс пароля", "Текущие сессии пользователя будут отозваны.",
                        dialog -> ui.action(dialog, () -> ui.client.call(ui.client.api.resetUser(account.id)), result -> {
                            if (account.id.equals(ui.user().id)) {
                                ui.request(() -> {
                                    ui.client.sessions.clear();
                                    return null;
                                }, ignored -> {
                                    ui.home();
                                    temporary(result);
                                });
                            } else {
                                userCard(result.user, page);
                                temporary(result);
                            }
                        }))));
    }

    private void userForm(User account, int page) {
        Fields fields = new Fields(ui);
        var name = fields.input("Имя", account == null ? "" : account.name, TEXT, 100);
        var email = fields.input("Электронная почта", account == null ? "" : account.email, EMAIL, 100);
        var viewer = fields.check("Наблюдатель", account == null || account.roles.contains("VIEWER"));
        var editor = fields.check("Редактор", account != null && account.roles.contains("EDITOR"));
        var admin = fields.check("Администратор", account != null && account.roles.contains("ADMIN"));
        var active = fields.check("Активная учетная запись", account == null || account.active);
        fields.open(account == null ? "Новый пользователь" : "Редактирование пользователя", "Сохранить", dialog -> {
            Set<String> roles = new LinkedHashSet<>();
            if (viewer.isChecked()) roles.add("VIEWER");
            if (editor.isChecked()) roles.add("EDITOR");
            if (admin.isChecked()) roles.add("ADMIN");
            if (roles.isEmpty()) throw new IllegalArgumentException("Выберите хотя бы одну роль");
            Map<String, Object> input = Map.of("name", Validation.required(Fields.value(name), 2, 100, "Имя"),
                    "email", email(Fields.value(email)), "roles", roles, "active", active.isChecked());
            if (account == null) {
                ui.action(dialog, () -> ui.client.call(ui.client.api.createUser(input)), result -> {
                    users(page);
                    temporary(result);
                });
            } else {
                ui.action(dialog, () -> ui.client.call(ui.client.api.editUser(account.id, input)), changed -> {
                    if (changed.id.equals(ui.user().id)) {
                        if (!changed.active) {
                            ui.request(() -> { ui.client.sessions.clear(); return null; }, ignored -> ui.home());
                            return;
                        }
                        ui.client.sessions.profile(changed);
                    }
                    if (ui.user().admin()) userCard(changed, page);
                    else ui.home();
                });
            }
        });
    }

    private void temporary(ProvisionedUser provisioned) {
        var value = ui.text("Передайте временный пароль пользователю " + provisioned.user.email + "\n\n"
                + provisioned.temporaryPassword, 16, false);
        value.setTextIsSelectable(true);
        var padding = ui.dp(24);
        value.setPadding(padding, padding, padding, padding);
        AlertDialog dialog = new MaterialAlertDialogBuilder(ui).setTitle("Временный пароль")
                .setView(value).setPositiveButton("Готово", null).create();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        ui.track(dialog);
    }

    void audit(int page) {
        if (!requireAdmin()) return;
        MainActivity.Listing list = ui.listing("Журнал аудита", ui::home, () -> audit(page));
        var input = Fields.input(ui, list.controls, "Пользователь, событие или описание", auditQuery, TEXT, 150);
        input.setSingleLine(true);
        var actions = ui.row(list.controls);
        ui.rowButton(actions, "Найти", () -> {
            ui.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(), 0);
            auditQuery = Fields.value(input).trim();
            audit(0);
        });
        ui.rowButton(actions, "Сортировка", () -> auditOrder(Fields.value(input).trim()));
        String query = auditQuery;
        String sort = auditSort;
        ui.request(() -> ui.client.call(ui.client.api.audit(page, 10, query, sort)), result -> {
            var rows = new ArrayList<RecordsAdapter.Row>();
            for (Audit event : result.content) {
                rows.add(new RecordsAdapter.Row(event.eventType, event.actor + " · " + timestamp(event.occurredAt)
                        + "\n" + event.details, () -> auditEvent(event, page), null));
            }
            list.rows(rows, "События не найдены");
            list.page(result, this::audit);
        }, list::failure);
    }

    private void auditOrder(String query) {
        Fields fields = new Fields(ui);
        var sort = fields.choice("Порядок", choices("occurredAt,desc", "Сначала новые", "occurredAt,asc", "Сначала старые",
                "actor,asc", "По пользователю", "eventType,asc", "По событию"), auditSort);
        fields.open("Сортировка журнала", "Применить", dialog -> {
            auditSort = sort.value();
            auditQuery = query;
            dialog.dismiss();
            audit(0);
        });
    }

    private void auditEvent(Audit event, int page) {
        LinearLayout body = ui.scroll("Событие аудита", () -> audit(page), true);
        body.addView(ui.text(event.eventType, 23, true));
        body.addView(ui.text(event.actor + " · " + timestamp(event.occurredAt), 16, false));
        body.addView(ui.text(event.details, 16, false));
        body.addView(ui.text("Тип записи · " + event.entityType, 14, false));
        if (event.entityId != null) body.addView(ui.text("UUID · " + event.entityId, 14, false));
        var correlation = ui.text("ID запроса · " + event.correlationId, 14, false);
        correlation.setTextIsSelectable(true);
        body.addView(correlation);
    }

    private boolean requireAdmin() {
        if (ui.user() != null && ui.user().admin()) return true;
        ui.home();
        return false;
    }

    private String roles(User account) {
        return account.roles.stream().map(role -> label(ROLES, role)).collect(Collectors.joining(", "));
    }

    private String email(String value) {
        String normalized = value.trim();
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(normalized).matches() || normalized.length() > 100) {
            throw new IllegalArgumentException("Проверьте электронную почту");
        }
        return normalized;
    }
}
