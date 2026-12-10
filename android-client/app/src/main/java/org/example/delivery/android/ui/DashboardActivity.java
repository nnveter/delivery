package org.example.delivery.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;

import org.example.delivery.android.R;
import org.example.delivery.android.model.ApiModels;
import org.example.delivery.android.util.UiText;

import java.util.List;
import java.util.function.Function;

/**
 * Аналитическая панель: итоговые показатели и группировки по клиенту (справочник),
 * статусу и вычисляемому приоритету. Группировки показываются горизонтальными полосами.
 */
public final class DashboardActivity extends SecureActivity {
    private ProgressBar progress;
    private SwipeRefreshLayout swipe;
    private TextView total;
    private TextView active;
    private TextView archived;
    private TextView fragile;
    private TextView avgPrice;
    private TextView avgWeight;
    private LinearLayout byClient;
    private LinearLayout byStatus;
    private LinearLayout byPriority;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_dashboard);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        progress = findViewById(R.id.progress);
        swipe = findViewById(R.id.swipe);
        total = tile(R.id.tileTotal, "Всего заказов");
        active = tile(R.id.tileActive, "Активных");
        archived = tile(R.id.tileArchived, "В архиве");
        fragile = tile(R.id.tileFragile, "Хрупкий груз");
        avgPrice = tile(R.id.tileAvgPrice, "Средняя стоимость");
        avgWeight = tile(R.id.tileAvgWeight, "Средний вес");
        byClient = findViewById(R.id.byClient);
        byStatus = findViewById(R.id.byStatus);
        byPriority = findViewById(R.id.byPriority);

        swipe.setColorSchemeResources(R.color.primary);
        swipe.setOnRefreshListener(this::load);
        load();
    }

    /** Подписывает плитку показателя и возвращает её поле значения. */
    private TextView tile(int tileId, String label) {
        View tile = findViewById(tileId);
        ((TextView) tile.findViewById(R.id.statLabel)).setText(label);
        return tile.findViewById(R.id.statValue);
    }

    private void load() {
        if (!swipe.isRefreshing()) progress.setVisibility(View.VISIBLE);
        enqueue(
                api().secureApi().analytics(),
                data -> {
                    progress.setVisibility(View.GONE);
                    swipe.setRefreshing(false);
                    if (data != null) render(data);
                },
                failure -> {
                    progress.setVisibility(View.GONE);
                    swipe.setRefreshing(false);
                    errorDialog("Не удалось загрузить аналитику", failure);
                }
        );
    }

    private void render(ApiModels.Analytics data) {
        total.setText(String.valueOf(data.total));
        active.setText(String.valueOf(data.active));
        archived.setText(String.valueOf(data.archived));
        fragile.setText(String.valueOf(data.fragile));
        avgPrice.setText(UiText.money(data.averagePrice));
        avgWeight.setText(UiText.weight(data.averageWeight));

        renderBars(byClient, data.byClient, name -> name);
        renderBars(byStatus, data.byStatus, UiText::statusCode);
        renderBars(byPriority, data.byPriority, UiText::priorityCode);
    }

    /** Строка «подпись — полоса — число»; длина полосы пропорциональна максимуму группы. */
    private void renderBars(LinearLayout container, @Nullable List<ApiModels.NamedCount> values,
                            Function<String, String> label) {
        container.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        if (values == null || values.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Нет данных");
            container.addView(empty);
            return;
        }
        long max = values.stream().mapToLong(v -> v.count).max().orElse(1);
        for (ApiModels.NamedCount item : values) {
            View row = inflater.inflate(R.layout.item_bar, container, false);
            ((TextView) row.findViewById(R.id.barLabel)).setText(label.apply(item.name));
            ((TextView) row.findViewById(R.id.barValue)).setText(String.valueOf(item.count));
            View bar = row.findViewById(R.id.bar);
            View rest = row.findViewById(R.id.barRest);
            float share = max == 0 ? 0f : (float) item.count / max;
            ((LinearLayout.LayoutParams) bar.getLayoutParams()).weight = share;
            ((LinearLayout.LayoutParams) rest.getLayoutParams()).weight = 1f - share;
            container.addView(row);
        }
    }
}
