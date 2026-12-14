package ru.mirea.fund.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import ru.mirea.fund.android.R;

import java.util.List;

public final class RecordsAdapter extends RecyclerView.Adapter<RecordsAdapter.Holder> {
    public interface Selection {
        boolean checked();
        boolean change(boolean checked);
    }

    public static final class Row {
        final String title, subtitle;
        final Runnable open;
        final Selection selection;

        public Row(String title, String subtitle, Runnable open, Selection selection) {
            this.title = title;
            this.subtitle = subtitle;
            this.open = open;
            this.selection = selection;
        }
    }

    private final List<Row> rows;

    public RecordsAdapter(List<Row> rows) { this.rows = rows; }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.row_record, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Row row = rows.get(position);
        holder.title.setText(row.title);
        holder.subtitle.setText(row.subtitle);
        holder.itemView.setOnClickListener(row.open == null ? null : view -> row.open.run());
        holder.itemView.setFocusable(row.open != null);
        holder.check.setOnCheckedChangeListener(null);
        holder.check.setVisibility(row.selection == null ? View.GONE : View.VISIBLE);
        if (row.selection != null) {
            holder.check.setContentDescription("Выбрать " + row.title);
            holder.check.setChecked(row.selection.checked());
            holder.check.setOnCheckedChangeListener((button, checked) -> {
                if (!row.selection.change(checked)) button.setChecked(row.selection.checked());
            });
        }
    }

    @Override public int getItemCount() { return rows.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title, subtitle;
        final CheckBox check;

        Holder(View root) {
            super(root);
            title = root.findViewById(R.id.row_title);
            subtitle = root.findViewById(R.id.row_subtitle);
            check = root.findViewById(R.id.selected);
        }
    }
}
