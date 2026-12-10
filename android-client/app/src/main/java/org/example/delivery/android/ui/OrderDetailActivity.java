package org.example.delivery.android.ui;

import android.content.Intent;
import android.os.Bundle;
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
import org.example.delivery.android.ui.adapter.NoteAdapter;
import org.example.delivery.android.util.PhoneFormatter;
import org.example.delivery.android.util.UiText;

/**
 * Карточка заказа: все поля, вычисляемый приоритет, архивирование/восстановление,
 * окончательное удаление (только ADMIN и только архивный заказ) и блок комментариев.
 */
public final class OrderDetailActivity extends SecureActivity {
    public static final String EXTRA_ORDER_ID = "order_id";

    private String orderId;
    private ApiModels.Order order;
    private MaterialToolbar toolbar;
    private TextView header;
    private TextView details;
    private TextView notesEmpty;
    private View edit;
    private TextView archive;
    private View permanentDelete;
    private View addNote;
    private NoteAdapter noteAdapter;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_order_detail);

        orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        if (orderId == null || orderId.trim().isEmpty()) {
            message("Не указан идентификатор заказа");
            finish();
            return;
        }

        toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        header = findViewById(R.id.header);
        details = findViewById(R.id.details);
        notesEmpty = findViewById(R.id.notesEmpty);
        edit = findViewById(R.id.edit);
        archive = findViewById(R.id.archive);
        permanentDelete = findViewById(R.id.permanentDelete);
        addNote = findViewById(R.id.addNote);

        boolean editor = currentUser().canEdit();
        // Наблюдатель читает комментарии, но не может их менять.
        noteAdapter = new NoteAdapter(note -> {
            if (editor) editNote(note);
        });
        RecyclerView notes = findViewById(R.id.notes);
        notes.setLayoutManager(new LinearLayoutManager(this));
        notes.setNestedScrollingEnabled(false);
        notes.setAdapter(noteAdapter);

        findViewById(R.id.actions).setVisibility(editor ? View.VISIBLE : View.GONE);
        addNote.setVisibility(editor ? View.VISIBLE : View.GONE);
        permanentDelete.setVisibility(View.GONE);

        edit.setOnClickListener(v -> {
            Intent intent = new Intent(this, OrderEditActivity.class);
            intent.putExtra(OrderEditActivity.EXTRA_ORDER_ID, orderId);
            startActivity(intent);
        });
        archive.setOnClickListener(v -> toggleArchive());
        permanentDelete.setOnClickListener(v -> permanentDelete());
        addNote.setOnClickListener(v -> editNote(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (orderId != null && api().session().hasAccessToken()) loadOrder();
    }

    private void loadOrder() {
        enqueue(
                api().secureApi().order(orderId),
                result -> {
                    order = result;
                    if (order == null) {
                        errorDialog("Заказ", "Карточка не найдена");
                        return;
                    }
                    renderOrder();
                    loadNotes();
                },
                failure -> errorDialog("Не удалось загрузить заказ", failure)
        );
    }

    private void renderOrder() {
        toolbar.setTitle("Заказ " + order.orderNumber);
        header.setText(UiText.status(order.status) + " · приоритет: " + UiText.priority(order.priority)
                + (order.archived ? "\nВ архиве с " + UiText.dateTime(order.archivedAt) : ""));
        header.setBackgroundResource(order.archived ? R.color.muted : R.color.primary);

        StringBuilder text = new StringBuilder();
        append(text, "Номер", order.orderNumber);
        append(text, "Клиент", order.clientName);
        append(text, "Телефон клиента", PhoneFormatter.display(order.clientPhone));
        append(text, "Откуда", order.pickupAddress);
        append(text, "Куда", order.deliveryAddress);
        append(text, "Описание", order.description);
        append(text, "Вес", UiText.weight(order.weight));
        append(text, "Стоимость", UiText.money(order.price));
        append(text, "Хрупкий груз", UiText.yesNo(order.fragile));
        append(text, "Статус", UiText.status(order.status));
        append(text, "Приоритет (вычисляемый)", UiText.priority(order.priority));
        append(text, "Теги", order.tags == null || order.tags.isEmpty() ? null : "#" + String.join("  #", order.tags));
        append(text, "Архив", UiText.yesNo(order.archived));
        append(text, "Создан", UiText.dateTime(order.createdAt));
        append(text, "Изменён", UiText.dateTime(order.updatedAt));
        append(text, "Версия", String.valueOf(order.version));
        details.setText(text.toString().trim());

        archive.setText(order.archived ? "Восстановить" : "В архив");
        permanentDelete.setVisibility(currentUser().isAdmin() && order.archived ? View.VISIBLE : View.GONE);
    }

    private void toggleArchive() {
        if (order == null) return;
        boolean restore = order.archived;
        new MaterialAlertDialogBuilder(this)
                .setTitle(restore ? "Восстановить заказ?" : "Переместить заказ в архив?")
                .setMessage("Операция будет записана в журнал аудита.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton(restore ? "Восстановить" : "В архив", (d, w) -> enqueue(
                        restore ? api().secureApi().restoreOrder(orderId) : api().secureApi().archiveOrder(orderId),
                        value -> {
                            if (value != null) order = value;
                            renderOrder();
                            message(restore ? "Заказ восстановлен" : "Заказ перемещён в архив");
                        },
                        failure -> errorDialog("Операция не выполнена", failure)))
                .show();
    }

    private void permanentDelete() {
        if (!currentUser().isAdmin() || order == null || !order.archived) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить заказ " + order.orderNumber + " навсегда?")
                .setMessage("Это необратимая операция: заказ, его теги и комментарии будут удалены из базы.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> enqueue(
                        api().secureApi().permanentDeleteOrder(orderId),
                        unused -> {
                            message("Заказ удалён");
                            finish();
                        },
                        failure -> errorDialog("Удаление не выполнено", failure)))
                .show();
    }

    // ---------------------------------------------------------------- комментарии

    private void loadNotes() {
        enqueue(
                api().secureApi().notes(orderId),
                notes -> {
                    noteAdapter.submit(notes);
                    notesEmpty.setVisibility(notes == null || notes.isEmpty() ? View.VISIBLE : View.GONE);
                },
                failure -> errorDialog("Не удалось загрузить комментарии", failure)
        );
    }

    /** Один диалог обслуживает создание, изменение и удаление комментария. */
    private void editNote(@Nullable ApiModels.Note note) {
        View view = getLayoutInflater().inflate(R.layout.dialog_note, null, false);
        EditText body = view.findViewById(R.id.noteBody);
        CheckBox pinned = view.findViewById(R.id.notePinned);
        TextView error = view.findViewById(R.id.noteError);

        if (note != null) {
            body.setText(note.body);
            pinned.setChecked(note.pinned);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(note == null ? "Новый комментарий" : "Изменение комментария")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null);
        if (note != null) builder.setNeutralButton("Удалить", null);

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String text = body.getText() == null ? "" : body.getText().toString().trim();
                if (text.isEmpty()) {
                    showError(error, "Введите текст комментария");
                    return;
                }
                ApiModels.NoteRequest request = new ApiModels.NoteRequest(
                        text, pinned.isChecked(), note == null ? null : note.version);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                enqueue(
                        note == null
                                ? api().secureApi().createNote(orderId, request)
                                : api().secureApi().updateNote(orderId, note.id, request),
                        saved -> {
                            dialog.dismiss();
                            loadNotes();
                        },
                        failure -> {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            showError(error, failure);
                        });
            });

            if (note != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("Удалить комментарий?")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Удалить", (d, w) -> enqueue(
                                        api().secureApi().deleteNote(orderId, note.id),
                                        unused -> {
                                            dialog.dismiss();
                                            loadNotes();
                                        },
                                        failure -> showError(error, failure)))
                                .show());
            }
        });
        dialog.show();
    }

    private static void append(StringBuilder out, String label, @Nullable String value) {
        out.append(label).append(": ").append(value == null || value.trim().isEmpty() ? "—" : value).append('\n');
    }

    private static void showError(TextView view, String text) {
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }
}
