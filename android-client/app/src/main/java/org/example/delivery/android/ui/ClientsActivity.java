package org.example.delivery.android.ui;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.example.delivery.android.R;
import org.example.delivery.android.model.ApiModels;
import org.example.delivery.android.ui.adapter.SimpleListAdapter;
import org.example.delivery.android.util.PhoneFormatter;
import org.example.delivery.android.util.UiText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Справочник клиентов. Просмотр доступен всем ролям; создание, изменение,
 * включение и отключение — только администратору.
 */
public final class ClientsActivity extends SecureActivity {
    private final List<ApiModels.Client> clients = new ArrayList<>();
    private SimpleListAdapter<ApiModels.Client> adapter;
    private EditText search;
    private View progress;
    private TextView summary;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_simple_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Клиенты");
        toolbar.setSubtitle(currentUser().isAdmin() ? "Нажмите на клиента, чтобы изменить" : "Только просмотр");
        toolbar.setNavigationOnClickListener(v -> finish());

        search = findViewById(R.id.search);
        search.setHint("ФИО, телефон, email или адрес");
        progress = findViewById(R.id.progress);
        summary = findViewById(R.id.summary);
        findViewById(R.id.searchButton).setOnClickListener(v -> renderFilter());

        boolean admin = currentUser().isAdmin();
        adapter = new SimpleListAdapter<>(client -> {
            if (admin) showClientActions(client);
        });
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        View add = findViewById(R.id.add);
        add.setVisibility(admin ? View.VISIBLE : View.GONE);
        add.setOnClickListener(v -> editClient(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null && api().session().hasAccessToken()) load();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        enqueue(
                api().secureApi().clients(false),
                result -> {
                    progress.setVisibility(View.GONE);
                    clients.clear();
                    if (result != null) clients.addAll(result);
                    renderFilter();
                },
                failure -> {
                    progress.setVisibility(View.GONE);
                    errorDialog("Не удалось загрузить клиентов", failure);
                }
        );
    }

    private void renderFilter() {
        String q = text(search).trim().toLowerCase(Locale.ROOT);
        List<SimpleListAdapter.Item<ApiModels.Client>> rows = clients.stream()
                .filter(c -> q.isEmpty()
                        || safe(c.fullName).toLowerCase(Locale.ROOT).contains(q)
                        || safe(c.phone).contains(q)
                        || safe(c.email).toLowerCase(Locale.ROOT).contains(q)
                        || safe(c.address).toLowerCase(Locale.ROOT).contains(q))
                .map(c -> new SimpleListAdapter.Item<>(
                        (c.active ? "" : "⛔ ") + c.fullName,
                        PhoneFormatter.display(c.phone)
                                + (c.email == null || c.email.isBlank() ? "" : " · " + c.email)
                                + "\n" + safe(c.address)
                                + "\n" + (c.active ? "активен" : "отключён"),
                        c))
                .collect(Collectors.toList());
        adapter.submit(rows);
        long active = clients.stream().filter(c -> c.active).count();
        summary.setText("Показано: " + rows.size() + " из " + clients.size() + " · активных: " + active);
        summary.setVisibility(View.VISIBLE);
    }

    private void showClientActions(ApiModels.Client client) {
        String[] actions = {"Изменить", client.active ? "Отключить" : "Включить"};
        new MaterialAlertDialogBuilder(this)
                .setTitle(client.fullName)
                .setItems(actions, (d, which) -> {
                    if (which == 0) editClient(client); else toggleActive(client);
                })
                .show();
    }

    private void toggleActive(ApiModels.Client client) {
        boolean target = !client.active;
        new MaterialAlertDialogBuilder(this)
                .setTitle(target ? "Включить клиента?" : "Отключить клиента?")
                .setMessage(target
                        ? "Клиент снова станет доступен при создании заказов."
                        : "На отключённого клиента нельзя оформить новый заказ. Существующие заказы сохранятся.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton(target ? "Включить" : "Отключить", (d, w) -> enqueue(
                        api().secureApi().setClientActive(client.id, target, client.version),
                        saved -> {
                            message(target ? "Клиент включён" : "Клиент отключён");
                            load();
                        },
                        failure -> errorDialog("Операция не выполнена", failure)))
                .show();
    }

    private void editClient(@Nullable ApiModels.Client existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_client, null, false);
        EditText fullName = view.findViewById(R.id.clientName);
        EditText phone = view.findViewById(R.id.clientPhone);
        EditText email = view.findViewById(R.id.clientEmail);
        EditText address = view.findViewById(R.id.clientAddress);
        CheckBox active = view.findViewById(R.id.clientActive);
        TextView error = view.findViewById(R.id.clientError);

        if (existing != null) {
            fullName.setText(existing.fullName);
            phone.setText(existing.phone);
            email.setText(existing.email);
            address.setText(existing.address);
            active.setChecked(existing.active);
        } else {
            active.setChecked(true);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новый клиент" : "Изменение клиента")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nameValue = text(fullName).trim();
            String phoneValue = PhoneFormatter.normalize(text(phone));
            String emailValue = text(email).trim();
            String addressValue = text(address).trim();

            if (nameValue.isEmpty()) {
                showError(error, "Введите ФИО клиента");
                return;
            }
            if (!PhoneFormatter.isValid(phoneValue)) {
                showError(error, "Телефон: 10–15 цифр, допускается + в начале (например, +79991234567)");
                return;
            }
            if (!emailValue.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(emailValue).matches()) {
                showError(error, "Некорректный email");
                return;
            }
            if (addressValue.isEmpty()) {
                showError(error, "Введите адрес клиента");
                return;
            }

            ApiModels.ClientRequest request = new ApiModels.ClientRequest();
            request.fullName = nameValue;
            request.phone = phoneValue;
            request.email = emailValue.isEmpty() ? null : emailValue;
            request.address = addressValue;
            request.active = active.isChecked();
            request.version = existing == null ? null : existing.version;

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            enqueue(
                    existing == null
                            ? api().secureApi().createClient(request)
                            : api().secureApi().updateClient(existing.id, request),
                    saved -> {
                        dialog.dismiss();
                        message(existing == null ? "Клиент добавлен" : "Клиент сохранён");
                        load();
                    },
                    failure -> {
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        showError(error, failure);
                    });
        }));
        dialog.show();
    }

    private static void showError(TextView view, String text) {
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }

    private static String text(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
