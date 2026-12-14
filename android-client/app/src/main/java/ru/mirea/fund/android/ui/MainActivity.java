package ru.mirea.fund.android.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import ru.mirea.fund.android.BuildConfig;
import ru.mirea.fund.android.R;
import ru.mirea.fund.android.model.FundModels.Page;
import ru.mirea.fund.android.model.FundModels.User;
import ru.mirea.fund.android.net.ApiFailure;
import ru.mirea.fund.android.net.FundClient;
import ru.mirea.fund.android.security.RefreshVault;
import ru.mirea.fund.android.security.Sessions;
import ru.mirea.fund.android.ui.adapter.RecordsAdapter;
import ru.mirea.fund.android.util.FundFormat;
import ru.mirea.fund.android.util.Validation;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

public final class MainActivity extends AppCompatActivity {
    @FunctionalInterface interface Job<T> { T run() throws IOException; }

    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static FundClient processClient;
    FundClient client;
    private FrameLayout content;
    private MaterialToolbar toolbar;
    private LinearProgressIndicator progress;
    private Runnable back;
    private long screen;
    private int pending;
    private boolean sessionScreen;
    private DonationScreens donations;
    private DirectoryScreens directories;
    private final List<AlertDialog> shown = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);
        var root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets system = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int bottom = Math.max(system.bottom, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom);
            view.setPadding(system.left, system.top, system.right, bottom);
            return insets;
        });
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
        content = findViewById(R.id.content);
        toolbar = findViewById(R.id.toolbar);
        progress = findViewById(R.id.progress);
        toolbar.setTitleTextColor(getColor(R.color.ink));
        if (processClient == null) {
            processClient = new FundClient(BuildConfig.API_BASE_URL,
                    new Sessions(new RefreshVault(getApplicationContext(), BuildConfig.API_BASE_URL)));
        }
        client = processClient;
        donations = new DonationScreens(this);
        directories = new DirectoryScreens(this);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.change_password) password(false);
            if (item.getItemId() == R.id.logout) logout();
            return true;
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (back != null) back.run();
                else finish();
            }
        });
        LinearLayout loading = scroll("Благофонд", null, false);
        loading.addView(text("Проверяем сессию…", 16, false));
        request(client::restore, restored -> {
            if (restored) enter();
            else login(null);
        }, error -> login(errorText(error)));
    }

    private void enter() {
        if (client.sessions.user().mustChangePassword) password(true);
        else home();
    }

    private void login(String reason) {
        donations.reset();
        directories.reset();
        View view = replace(R.layout.screen_login, "", null, false);
        TextInputEditText email = view.findViewById(R.id.email);
        TextInputEditText password = view.findViewById(R.id.password);
        TextView error = view.findViewById(R.id.login_error);
        MaterialButton button = view.findViewById(R.id.sign_in);
        if (reason != null) inlineError(error, reason);
        button.setOnClickListener(clicked -> {
            String account = Fields.value(email).trim();
            String secret = Fields.value(password);
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(account).matches() || account.length() > 100
                    || secret.isEmpty() || secret.length() > 72) {
                inlineError(error, "Введите электронную почту и пароль");
                return;
            }
            error.setVisibility(View.GONE);
            button.setEnabled(false);
            request(() -> {
                client.login(account, secret);
                return null;
            }, ignored -> {
                password.setText("");
                enter();
            }, failure -> {
                button.setEnabled(true);
                inlineError(error, errorText(failure));
            });
        });
        password.setOnEditorActionListener((view1, action, event) ->
                action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE && button.performClick());
    }

    private void inlineError(TextView field, String reason) {
        field.setText(reason);
        field.setVisibility(View.VISIBLE);
    }

    User user() { return client.sessions.user(); }

    void home() {
        if (user() == null) {
            login(null);
            return;
        }
        if (user().mustChangePassword) {
            password(true);
            return;
        }
        LinearLayout body = scroll("Благофонд", null, true);
        body.addView(text(user().name, 29, true));
        body.addView(text(user().email, 14, false));
        body.addView(text(user().roles.stream().map(role -> FundFormat.label(FundFormat.ROLES, role))
                .collect(Collectors.joining(" · ")), 14, false));
        body.addView(button("Пожертвования", donations::list));
        body.addView(button("Аналитика", directories::analytics));
        body.addView(button("Доноры", directories::donors));
        if (user().admin()) {
            body.addView(button("Пользователи", () -> directories.users(0)));
            body.addView(button("Журнал аудита", () -> directories.audit(0)));
        }
        request(() -> client.call(client.api.currentUser()), current -> {
            User previous = user();
            client.sessions.profile(current);
            if (!current.roles.equals(previous.roles) || !current.email.equals(previous.email)
                    || !current.name.equals(previous.name) || current.mustChangePassword) enter();
        }, ignored -> {});
    }

    private void password(boolean mandatory) {
        Fields fields = new Fields(this);
        fields.body.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        int hidden = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        var before = fields.input("Текущий пароль", "", hidden, 72);
        var after = fields.input("Новый пароль", "", hidden, 72);
        var repeat = fields.input("Повторите пароль", "", hidden, 72);
        if (mandatory) {
            LinearLayout body = scroll("Смена временного пароля", null, false);
            body.addView(text("Задайте новый пароль, чтобы продолжить работу.", 17, true));
            body.addView(text("От 12 символов, с заглавной и строчной буквами и цифрой.", 14, false));
            ((ViewGroup) fields.root).removeView(fields.body);
            body.addView(fields.body);
            MaterialButton save = button("Сохранить пароль", null);
            save.setOnClickListener(view -> updatePassword(before, after, repeat, save, null));
            body.addView(save);
            body.addView(button("Выйти", this::logout));
        } else {
            fields.open("Смена пароля", "Сохранить",
                    dialog -> updatePassword(before, after, repeat, dialog.getButton(AlertDialog.BUTTON_POSITIVE), dialog));
        }
    }

    private void updatePassword(TextInputEditText beforeField, TextInputEditText afterField, TextInputEditText repeat,
                                View button, AlertDialog dialog) {
        String before = Fields.value(beforeField);
        String after = Fields.value(afterField);
        if (before.isEmpty() || !after.equals(Fields.value(repeat)) || !Validation.password(after) || before.equals(after)) {
            message("Введите текущий пароль и дважды новый. Новый пароль должен отличаться, содержать от 12 символов, заглавную и строчную буквы и цифру.");
            return;
        }
        button.setEnabled(false);
        request(() -> {
            client.changePassword(before, after);
            return null;
        }, ignored -> {
            if (dialog != null) dialog.dismiss();
            beforeField.setText("");
            afterField.setText("");
            repeat.setText("");
            toast("Пароль изменен");
            home();
        }, failure -> {
            button.setEnabled(true);
            message(errorText(failure));
        });
    }

    private void logout() {
        LinearLayout body = scroll("Благофонд", null, false);
        body.addView(text("Завершаем сессию…", 16, false));
        sessionScreen = false;
        request(() -> {
            client.logout();
            return null;
        }, ignored -> login(null), error -> login("Сессия на устройстве завершена. " + errorText(error)));
    }

    <T> void request(Job<T> work, Consumer<T> success, Consumer<Exception> failure) {
        long current = screen;
        boolean hadSession = user() != null;
        progress.setVisibility(View.VISIBLE);
        pending++;
        IO.execute(() -> {
            T value;
            try {
                value = work.run();
            } catch (Exception error) {
                runOnUiThread(() -> finishRequest(current, hadSession, () -> failure.accept(error)));
                return;
            }
            runOnUiThread(() -> finishRequest(current, false, () -> success.accept(value)));
        });
    }

    private void finishRequest(long current, boolean hadSession, Runnable result) {
        pending--;
        if (isFinishing() || isDestroyed()) return;
        if (pending == 0) progress.setVisibility(View.GONE);
        if (hadSession && user() == null && sessionScreen) {
            login("Сессия истекла. Войдите снова.");
            return;
        }
        if (current == screen) result.run();
    }

    <T> void action(AlertDialog dialog, Job<T> work, Consumer<T> success) {
        View save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setEnabled(false);
        request(work, result -> {
            dialog.dismiss();
            success.accept(result);
        }, error -> {
            save.setEnabled(true);
            message(errorText(error));
        });
    }

    <T> void request(Job<T> work, Consumer<T> success) {
        request(work, success, failure -> message(errorText(failure)));
    }

    String errorText(Exception error) {
        if (error instanceof ApiFailure) {
            ApiFailure failure = (ApiFailure) error;
            String message = failure.getMessage();
            return failure.correlationId == null ? message : message + "\nКод запроса " + failure.correlationId;
        }
        if (error instanceof SocketTimeoutException) return "Сервер не ответил вовремя. Повторите запрос.";
        if (error instanceof IOException) {
            String details = error.getMessage();
            return details != null && details.matches(".*[А-Яа-яЁё].*") ? details
                    : "Не удалось связаться с сервером. Проверьте запуск backend и адрес API.";
        }
        if (error instanceof IllegalArgumentException || error instanceof IllegalStateException) return error.getMessage();
        return "Не удалось обработать ответ сервера";
    }

    View replace(int layout, String title, Runnable previous, boolean accountMenu) {
        screen++;
        for (AlertDialog dialog : new ArrayList<>(shown)) dialog.dismiss();
        content.removeAllViews();
        View view = getLayoutInflater().inflate(layout, content, false);
        content.addView(view);
        header(title, previous, accountMenu);
        return view;
    }

    LinearLayout scroll(String title, Runnable previous, boolean accountMenu) {
        screen++;
        for (AlertDialog dialog : new ArrayList<>(shown)) dialog.dismiss();
        header(title, previous, accountMenu);
        content.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setPadding(dp(20), dp(14), dp(20), dp(24));
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        content.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        return body;
    }

    void track(AlertDialog dialog) {
        shown.add(dialog);
        dialog.setOnDismissListener(ignored -> shown.remove(dialog));
    }

    private void header(String title, Runnable previous, boolean accountMenu) {
        back = previous;
        sessionScreen = user() != null;
        toolbar.setVisibility(title.isEmpty() ? View.GONE : View.VISIBLE);
        toolbar.setTitle(title);
        if (previous == null) toolbar.setNavigationIcon(null);
        else toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationContentDescription("Назад");
        toolbar.setNavigationOnClickListener(view -> { if (back != null) back.run(); });
        toolbar.getMenu().clear();
        if (accountMenu) toolbar.inflateMenu(R.menu.account);
    }

    Listing listing(String title, Runnable previous, Runnable refresh) {
        View root = replace(R.layout.screen_list, title, previous, true);
        SwipeRefreshLayout swipe = root.findViewById(R.id.swipe);
        swipe.setColorSchemeResources(R.color.forest);
        swipe.setOnRefreshListener(refresh::run);
        RecyclerView rows = root.findViewById(R.id.records);
        rows.setLayoutManager(new LinearLayoutManager(this));
        return new Listing(root, rows, swipe);
    }

    TextView text(String value, int size, boolean important) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(important ? R.color.ink : R.color.muted));
        if (important) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        view.setPadding(0, dp(4), 0, dp(6));
        return view;
    }

    MaterialButton button(String value, Runnable action) {
        MaterialButton button = new MaterialButton(this);
        button.setText(value);
        button.setAllCaps(false);
        if (action != null) button.setOnClickListener(view -> action.run());
        return button;
    }

    LinearLayout row(LinearLayout body) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    MaterialButton rowButton(LinearLayout row, String label, Runnable action) {
        MaterialButton button = button(label, action);
        button.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.soft)));
        button.setTextColor(getColor(R.color.forest_dark));
        button.setTextSize(13);
        button.setPadding(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMarginEnd(dp(5));
        row.addView(button, params);
        return button;
    }

    void message(String value) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setMessage(value)
                .setPositiveButton("Закрыть", null).show();
        track(dialog);
    }

    void confirm(String title, String value, Consumer<AlertDialog> yes) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(title).setMessage(value)
                .setNegativeButton("Отмена", null).setPositiveButton("Подтвердить", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> yes.accept(dialog));
        track(dialog);
    }

    void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_SHORT).show(); }
    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    final class Listing {
        final LinearLayout controls;
        final RecyclerView rows;
        final SwipeRefreshLayout swipe;
        final View pagination;
        final View previous;
        final View next;
        final TextView label;

        Listing(View root, RecyclerView rows, SwipeRefreshLayout swipe) {
            controls = root.findViewById(R.id.list_controls);
            pagination = root.findViewById(R.id.pagination);
            previous = root.findViewById(R.id.previous);
            next = root.findViewById(R.id.next);
            label = root.findViewById(R.id.page_label);
            this.rows = rows;
            this.swipe = swipe;
            pagination.setVisibility(View.GONE);
        }

        void rows(List<RecordsAdapter.Row> values, String empty) {
            rows.setAdapter(new RecordsAdapter(values.isEmpty()
                    ? List.of(new RecordsAdapter.Row(empty, "", null, null)) : values));
            swipe.setRefreshing(false);
        }

        void failure(Exception error) {
            swipe.setRefreshing(false);
            message(errorText(error));
        }

        void page(Page<?> result, IntConsumer change) {
            pagination.setVisibility(View.VISIBLE);
            previous.setEnabled(result.page > 0);
            next.setEnabled(result.page + 1 < result.totalPages);
            int visiblePage = result.totalPages == 0 ? 0 : result.page + 1;
            label.setText(visiblePage + " / " + result.totalPages + " · всего " + result.totalElements);
            previous.setOnClickListener(view -> change.accept(result.page - 1));
            next.setOnClickListener(view -> change.accept(result.page + 1));
        }
    }
}
