package org.example.delivery.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.example.delivery.android.R;
import org.example.delivery.android.model.ApiModels;
import org.example.delivery.android.util.UiText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * RecyclerView-адаптер списка заказов с множественным выбором для массовых операций.
 *
 * <p>Выбор хранится по id заказа, поэтому переживает перерисовку строк. При загрузке
 * новой страницы из выбора удаляются заказы, которых больше нет на экране.</p>
 */
public final class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Holder> {
    private final List<ApiModels.Order> items = new ArrayList<>();
    private final Set<String> selectedIds = new HashSet<>();
    private final boolean selectionEnabled;
    private final Consumer<ApiModels.Order> openOrder;
    private final Consumer<Set<String>> selectionChanged;

    public OrderAdapter(boolean selectionEnabled,
                        Consumer<ApiModels.Order> openOrder,
                        Consumer<Set<String>> selectionChanged) {
        this.selectionEnabled = selectionEnabled;
        this.openOrder = openOrder;
        this.selectionChanged = selectionChanged;
    }

    public void submit(List<ApiModels.Order> values) {
        items.clear();
        if (values != null) items.addAll(values);
        Set<String> currentIds = new HashSet<>();
        for (ApiModels.Order item : items) currentIds.add(item.id);
        selectedIds.retainAll(currentIds);
        notifyDataSetChanged();
        notifySelection();
    }

    public Set<String> selectedIds() {
        return Collections.unmodifiableSet(new HashSet<>(selectedIds));
    }

    public void selectAll() {
        for (ApiModels.Order item : items) selectedIds.add(item.id);
        notifyDataSetChanged();
        notifySelection();
    }

    public void clearSelection() {
        selectedIds.clear();
        notifyDataSetChanged();
        notifySelection();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_order, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.Order order = items.get(position);

        holder.number.setText(order.orderNumber + (order.archived ? "  · архив" : ""));
        holder.status.setText(UiText.status(order.status));
        holder.client.setText(order.clientName == null ? "—" : order.clientName);
        holder.route.setText(safe(order.pickupAddress) + "  →  " + safe(order.deliveryAddress));
        holder.meta.setText(UiText.money(order.price)
                + " · " + UiText.weight(order.weight)
                + (order.fragile ? " · хрупкий" : "")
                + (order.tags == null || order.tags.isEmpty() ? "" : " · #" + String.join(" #", order.tags)));
        holder.priority.setText("Приоритет: " + UiText.priority(order.priority));
        holder.priority.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), priorityColor(order.priority)));
        holder.itemView.setAlpha(order.archived ? 0.6f : 1f);

        holder.selected.setVisibility(selectionEnabled ? View.VISIBLE : View.GONE);
        holder.selected.setOnCheckedChangeListener(null);
        holder.selected.setChecked(selectedIds.contains(order.id));
        holder.selected.setOnCheckedChangeListener((button, checked) -> {
            if (checked) selectedIds.add(order.id); else selectedIds.remove(order.id);
            notifySelection();
        });

        holder.itemView.setOnClickListener(v -> openOrder.accept(order));
        holder.itemView.setOnLongClickListener(v -> {
            if (!selectionEnabled) return false;
            holder.selected.setChecked(!holder.selected.isChecked());
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static int priorityColor(ApiModels.PriorityLevel priority) {
        if (priority == null) return R.color.muted;
        return switch (priority) {
            case URGENT -> R.color.danger;
            case HIGH -> R.color.warning;
            case NORMAL -> R.color.primary;
            case LOW, NOT_APPLICABLE -> R.color.muted;
        };
    }

    private void notifySelection() {
        selectionChanged.accept(selectedIds());
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final CheckBox selected;
        final TextView number;
        final TextView status;
        final TextView client;
        final TextView route;
        final TextView meta;
        final TextView priority;

        Holder(@NonNull View itemView) {
            super(itemView);
            selected = itemView.findViewById(R.id.selected);
            number = itemView.findViewById(R.id.number);
            status = itemView.findViewById(R.id.status);
            client = itemView.findViewById(R.id.client);
            route = itemView.findViewById(R.id.route);
            meta = itemView.findViewById(R.id.meta);
            priority = itemView.findViewById(R.id.priority);
        }
    }
}
