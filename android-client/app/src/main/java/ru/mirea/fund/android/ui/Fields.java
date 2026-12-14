package ru.mirea.fund.android.ui;

import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Spinner;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import ru.mirea.fund.android.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class Fields {
    final MainActivity ui;
    final View root;
    final LinearLayout body;

    Fields(MainActivity ui) {
        this.ui = ui;
        root = ui.getLayoutInflater().inflate(R.layout.dialog_fields, null);
        body = root.findViewById(R.id.fields);
    }

    TextInputEditText input(String label, String value, int type, int max) {
        return input(ui, body, label, value, type, max);
    }

    static TextInputEditText input(MainActivity ui, LinearLayout body, String label, String value, int type, int max) {
        TextInputLayout field = new TextInputLayout(ui, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        field.setHint(label);
        TextInputEditText edit = new TextInputEditText(field.getContext());
        edit.setInputType(type);
        edit.setFilters(new InputFilter[] { new InputFilter.LengthFilter(max) });
        if ((type & InputType.TYPE_TEXT_VARIATION_PASSWORD) == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            field.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
            edit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            edit.setSaveEnabled(false);
        }
        edit.setText(value);
        field.addView(edit, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = ui.dp(8);
        body.addView(field, params);
        return edit;
    }

    Choice choice(String label, Map<String, String> options, String selected) {
        if (options.isEmpty()) throw new IllegalArgumentException("Нет доступных вариантов · " + label);
        var title = ui.text(label, 14, false);
        body.addView(title);
        List<String> keys = new ArrayList<>(options.keySet());
        Spinner spinner = new Spinner(ui);
        spinner.setContentDescription(label);
        spinner.setMinimumHeight(ui.dp(48));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(ui, android.R.layout.simple_spinner_item,
                new ArrayList<>(options.values()));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, keys.indexOf(selected)));
        body.addView(spinner, new LinearLayout.LayoutParams(-1, -2));
        return new Choice(spinner, keys, title);
    }

    CheckBox check(String label, boolean checked) {
        CheckBox box = new CheckBox(ui);
        box.setText(label);
        box.setChecked(checked);
        body.addView(box, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    void open(String title, String submit, Consumer<AlertDialog> callback) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(ui).setTitle(title).setView(root)
                .setNegativeButton("Отмена", null).setPositiveButton(submit, null).create();
        dialog.show();
        ui.track(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                callback.accept(dialog);
            } catch (IllegalArgumentException error) {
                ui.message(error.getMessage());
            }
        });
    }

    static String value(TextInputEditText field) { return String.valueOf(field.getText()); }

    static final class Choice {
        final Spinner spinner;
        final List<String> keys;
        final View title;

        Choice(Spinner spinner, List<String> keys, View title) {
            this.spinner = spinner;
            this.keys = keys;
            this.title = title;
        }

        String value() { return keys.get(spinner.getSelectedItemPosition()); }

        void visible(boolean visible) {
            spinner.setVisibility(visible ? View.VISIBLE : View.GONE);
            title.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }
}
