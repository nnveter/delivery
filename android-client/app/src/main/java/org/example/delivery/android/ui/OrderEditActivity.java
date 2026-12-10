package org.example.delivery.android.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;

import org.example.delivery.android.R;
import org.example.delivery.android.model.ApiModels;
import org.example.delivery.android.util.OrderValidator;
import org.example.delivery.android.util.StatusRules;
import org.example.delivery.android.util.UiText;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Создание и изменение заказа.
 *
 * <p>Справочник клиентов загружается с backend. Форма проверяется на клиенте
 * ({@link OrderValidator}), статус выбирается только из допустимых переходов
 * ({@link StatusRules}), при изменении передаётся актуальная version для
 * оптимистической блокировки (конфликт → HTTP 409).</p>
 */
public final class OrderEditActivity extends SecureActivity {
    public static final String EXTRA_ORDER_ID = "order_id";

    private EditText orderNumber;
    private Spinner client;
    private EditText pickupAddress;
    private EditText deliveryAddress;
    private EditText description;
    private EditText weight;
    private EditText price;
    private CheckBox fragile;
    private Spinner status;
    private EditText tags;
    private TextView statusHint;
    private ProgressBar progress;
    private View save;

    /** Элементы выпадающего списка клиентов (индекс 0 — подсказка «выберите»). */
    private final List<ApiModels.Client> clients = new ArrayList<>();
    private List<ApiModels.DeliveryStatus> statusOptions = new ArrayList<>();
    private ApiModels.Order order;
    private String orderId;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().canEdit()) {
            message("Недостаточно прав для изменения заказов");
            finish();
            return;
        }
        setContentView(R.layout.activity_order_edit);

        orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        bindViews();
        setStatusOptions(null);
        save.setOnClickListener(v -> save());
        loadClients();
    }

    private void bindViews() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(orderId == null ? "Новый заказ" : "Изменение заказа");

        orderNumber = findViewById(R.id.orderNumber);
        client = findViewById(R.id.client);
        pickupAddress = findViewById(R.id.pickupAddress);
        deliveryAddress = findViewById(R.id.deliveryAddress);
        description = findViewById(R.id.description);
        weight = findViewById(R.id.weight);
        price = findViewById(R.id.price);
        fragile = findViewById(R.id.fragile);
        status = findViewById(R.id.status);
        statusHint = findViewById(R.id.statusHint);
        tags = findViewById(R.id.tags);
        save = findViewById(R.id.save);
        progress = findViewById(R.id.progress);
    }

    private void loadClients() {
        setLoading(true);
        enqueue(
                api().secureApi().clients(false),
                result -> {
                    clients.clear();
                    if (result != null) clients.addAll(result);
                    if (orderId == null) {
                        renderClients(null);
                        setLoading(false);
                    } else {
                        loadOrder();
                    }
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось загрузить справочник клиентов", failure);
                }
        );
    }

    /**
     * В списке показываются активные клиенты; неактивный клиент остаётся, только если он
     * уже указан в редактируемом заказе (backend запрещает новые заказы неактивным клиентам).
     */
    private void renderClients(@Nullable String selectedId) {
        clients.removeIf(c -> !c.active && (selectedId == null || !selectedId.equals(c.id)));
        List<String> labels = new ArrayList<>();
        labels.add("— выберите клиента —");
        int selected = 0;
        for (int i = 0; i < clients.size(); i++) {
            labels.add(UiText.client(clients.get(i)));
            if (clients.get(i).id.equals(selectedId)) selected = i + 1;
        }
        client.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        client.setSelection(selected);
    }

    private void setStatusOptions(@Nullable ApiModels.DeliveryStatus current) {
        statusOptions = StatusRules.selectable(current);
        List<String> labels = new ArrayList<>();
        for (ApiModels.DeliveryStatus value : statusOptions) labels.add(UiText.status(value));
        status.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        int index = current == null ? 0 : statusOptions.indexOf(current);
        status.setSelection(Math.max(0, index));

        if (current == null) {
            statusHint.setText("Обычно новый заказ создаётся в статусе «Создан».");
        } else if (StatusRules.isFinal(current)) {
            statusHint.setText("Заказ завершён — статус больше не меняется.");
        } else {
            statusHint.setText("Доступны только допустимые переходы из статуса «" + UiText.status(current) + "».");
        }
    }

    private void loadOrder() {
        enqueue(
                api().secureApi().order(orderId),
                result -> {
                    setLoading(false);
                    if (result == null) {
                        errorDialog("Заказ", "Карточка не найдена");
                        return;
                    }
                    order = result;
                    populate(result);
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось загрузить заказ", failure);
                }
        );
    }

    private void populate(ApiModels.Order value) {
        orderNumber.setText(value.orderNumber);
        renderClients(value.clientId);
        pickupAddress.setText(value.pickupAddress);
        deliveryAddress.setText(value.deliveryAddress);
        description.setText(value.description);
        weight.setText(UiText.plain(value.weight));
        price.setText(UiText.plain(value.price));
        fragile.setChecked(value.fragile);
        tags.setText(value.tags == null ? "" : TextUtils.join(", ", value.tags));
        setStatusOptions(value.status);
    }

    private void save() {
        ApiModels.OrderRequest request = buildRequest();
        if (request == null) return;

        setLoading(true);
        boolean create = orderId == null;
        enqueue(
                create ? api().secureApi().createOrder(request) : api().secureApi().updateOrder(orderId, request),
                saved -> {
                    setLoading(false);
                    message(create
                            ? "Заказ " + (saved == null ? "" : saved.orderNumber) + " создан"
                            : "Заказ сохранён");
                    finish();
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось сохранить заказ", failure);
                }
        );
    }

    @Nullable
    private ApiModels.OrderRequest buildRequest() {
        int clientPosition = client.getSelectedItemPosition();
        String clientId = clientPosition <= 0 || clientPosition > clients.size()
                ? null : clients.get(clientPosition - 1).id;

        OrderValidator.Input input = new OrderValidator.Input();
        input.orderNumber = value(orderNumber);
        input.clientId = clientId;
        input.pickupAddress = value(pickupAddress);
        input.deliveryAddress = value(deliveryAddress);
        input.weight = value(weight);
        input.price = value(price);
        input.tags = value(tags);

        Map<String, String> errors = OrderValidator.validate(input);
        if (!errors.isEmpty()) {
            showErrors(errors);
            return null;
        }

        ApiModels.OrderRequest request = new ApiModels.OrderRequest();
        request.orderNumber = nullable(input.orderNumber);
        request.clientId = clientId;
        request.pickupAddress = input.pickupAddress.trim();
        request.deliveryAddress = input.deliveryAddress.trim();
        request.description = nullable(value(description));
        request.weight = OrderValidator.parseAmount(input.weight);
        request.price = OrderValidator.parseAmount(input.price);
        request.fragile = fragile.isChecked();
        request.status = statusOptions.get(Math.max(0, status.getSelectedItemPosition()));
        request.tags = OrderValidator.parseTags(input.tags);
        // Актуальная версия: если заказ успели изменить в другом клиенте, сервер вернёт 409.
        request.version = order == null ? null : order.version;
        return request;
    }

    private void showErrors(Map<String, String> errors) {
        View first = null;
        for (Map.Entry<String, String> entry : errors.entrySet()) {
            EditText field = switch (entry.getKey()) {
                case "orderNumber" -> orderNumber;
                case "pickupAddress" -> pickupAddress;
                case "deliveryAddress" -> deliveryAddress;
                case "weight" -> weight;
                case "price" -> price;
                case "tags" -> tags;
                default -> null;
            };
            if (field != null) {
                field.setError(entry.getValue());
                if (first == null) first = field;
            } else if ("clientId".equals(entry.getKey())) {
                message(entry.getValue());
                if (first == null) first = client;
            }
        }
        if (first != null) first.requestFocus();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        save.setEnabled(!loading);
    }

    @Nullable
    private static String nullable(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String value(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }
}
