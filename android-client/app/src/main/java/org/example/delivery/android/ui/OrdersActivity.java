package org.example.delivery.android.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import org.example.delivery.android.R;
import org.example.delivery.android.model.ApiModels;
import org.example.delivery.android.ui.adapter.OrderAdapter;
import org.example.delivery.android.util.FileTransferUtil;
import org.example.delivery.android.util.UiText;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

/**
 * Список заказов: умный серверный фильтр, серверная пагинация и сортировка,
 * SwipeRefreshLayout, массовые операции, импорт и экспорт CSV, переход в карточку.
 */
public final class OrdersActivity extends SecureActivity {
    private static final int PAGE_SIZE = 20;
    private static final MediaType CSV = MediaType.parse("text/csv");

    /** Варианты сортировки: подпись → параметр sort backend. */
    private static final String[] SORT_LABELS = {
            "Сначала новые", "Сначала старые", "По номеру", "По клиенту", "По статусу",
            "Сначала дорогие", "Сначала дешёвые", "Сначала тяжёлые", "По приоритету", "Недавно изменённые"
    };
    private static final String[] SORT_VALUES = {
            "created,desc", "created,asc", "number,asc", "client,asc", "status,asc",
            "price,desc", "price,asc", "weight,desc", "priority,desc", "updated,desc"
    };

    private MaterialToolbar toolbar;
    private TextInputEditText search;
    private SwipeRefreshLayout swipe;
    private TextView pageInfo;
    private TextView emptyView;
    private View previous;
    private View next;
    private OrderAdapter adapter;

    private int page;
    private int totalPages;
    private String query = "";
    private int sortIndex;
    private boolean loadedOnce;
    private ApiModels.ImportMode pendingImportMode = ApiModels.ImportMode.CREATE_ONLY;

    private ActivityResultLauncher<String[]> openCsv;
    private ActivityResultLauncher<String> createCsv;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_orders);

        toolbar = findViewById(R.id.toolbar);
        search = findViewById(R.id.search);
        swipe = findViewById(R.id.swipe);
        pageInfo = findViewById(R.id.pageInfo);
        emptyView = findViewById(R.id.empty);
        previous = findViewById(R.id.previous);
        next = findViewById(R.id.next);
        FloatingActionButton add = findViewById(R.id.add);
        RecyclerView list = findViewById(R.id.list);

        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_orders);
        configureMenu(toolbar.getMenu());
        toolbar.setOnMenuItemClickListener(this::onToolbarItem);

        findViewById(R.id.searchButton).setOnClickListener(v -> applySearch());
        findViewById(R.id.filterHelp).setOnClickListener(v -> showFilterHelp());
        search.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                applySearch();
                return true;
            }
            return false;
        });

        boolean editor = currentUser().canEdit();
        adapter = new OrderAdapter(
                editor,
                this::openOrder,
                selected -> toolbar.setSubtitle(selected.isEmpty() ? sortSubtitle() : "Выбрано: " + selected.size())
        );
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        toolbar.setSubtitle(sortSubtitle());

        swipe.setColorSchemeResources(R.color.primary);
        swipe.setOnRefreshListener(this::load);
        previous.setOnClickListener(v -> {
            if (page > 0) {
                page--;
                load();
            }
        });
        next.setOnClickListener(v -> {
            if (page + 1 < totalPages) {
                page++;
                load();
            }
        });

        // Кнопка создания показывается только роли с правом редактирования.
        add.setVisibility(editor ? View.VISIBLE : View.GONE);
        add.setOnClickListener(v -> startActivity(new Intent(this, OrderEditActivity.class)));

        openCsv = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) previewImport(uri);
        });
        createCsv = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
            if (uri != null) exportTo(uri);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Список перечитывается при возврате из карточки/формы, чтобы показать изменения.
        if (adapter != null && api().session().hasAccessToken()) load();
    }

    private void configureMenu(Menu menu) {
        boolean editor = currentUser().canEdit();
        menu.findItem(R.id.action_bulk).setVisible(editor);
        menu.findItem(R.id.action_select_all).setVisible(editor);
        menu.findItem(R.id.action_import).setVisible(editor);
        // Экспорт разрешён и наблюдателю (GET /api/orders/export доступен VIEWER).
        menu.findItem(R.id.action_export).setVisible(true);
    }

    private boolean onToolbarItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_sort) {
            chooseSort();
        } else if (id == R.id.action_bulk) {
            showBulkMenu();
        } else if (id == R.id.action_select_all) {
            if (adapter.selectedIds().isEmpty()) adapter.selectAll(); else adapter.clearSelection();
        } else if (id == R.id.action_import) {
            chooseImportMode();
        } else if (id == R.id.action_export) {
            createCsv.launch("orders-" + LocalDate.now() + ".csv");
        } else if (id == R.id.action_refresh) {
            load();
        } else {
            return false;
        }
        return true;
    }

    private void applySearch() {
        query = text(search).trim();
        page = 0;
        load();
    }

    private void load() {
        if (!api().session().hasAccessToken()) return;
        swipe.setRefreshing(true);
        enqueue(
                api().secureApi().orders(query, page, PAGE_SIZE, SORT_VALUES[sortIndex]),
                result -> {
                    swipe.setRefreshing(false);
                    if (result == null) return;
                    // Если после архивирования/фильтра текущая страница исчезла — уходим на последнюю.
                    if (result.totalPages > 0 && result.page >= result.totalPages) {
                        page = result.totalPages - 1;
                        load();
                        return;
                    }
                    loadedOnce = true;
                    totalPages = result.totalPages;
                    page = result.page;
                    adapter.submit(result.content);
                    emptyView.setVisibility(result.totalElements == 0 ? View.VISIBLE : View.GONE);
                    pageInfo.setText("Стр. " + (page + 1) + " из " + Math.max(1, totalPages)
                            + " · заказов: " + result.totalElements);
                    previous.setEnabled(!result.first);
                    next.setEnabled(!result.last);
                },
                failure -> {
                    swipe.setRefreshing(false);
                    errorDialog(loadedOnce ? "Не удалось обновить список" : "Не удалось загрузить заказы", failure);
                }
        );
    }

    private void openOrder(ApiModels.Order order) {
        Intent intent = new Intent(this, OrderDetailActivity.class);
        intent.putExtra(OrderDetailActivity.EXTRA_ORDER_ID, order.id);
        startActivity(intent);
    }

    private String sortSubtitle() {
        return "Сортировка: " + SORT_LABELS[sortIndex].toLowerCase(java.util.Locale.forLanguageTag("ru"));
    }

    private void chooseSort() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Сортировка")
                .setSingleChoiceItems(SORT_LABELS, sortIndex, (dialog, which) -> {
                    sortIndex = which;
                    page = 0;
                    toolbar.setSubtitle(sortSubtitle());
                    dialog.dismiss();
                    load();
                })
                .show();
    }

    private void showFilterHelp() {
        errorDialog("Умный фильтр",
                "Свободный текст ищет по номеру, адресам, описанию и клиенту. Дополнительно:\n\n"
                        + "клиент:Иванов\n"
                        + "статус:создан | подтвержден | назначен | забран | в_пути | доставлен | отменен\n"
                        + "хрупкий:да / хрупкий:нет\n"
                        + "приоритет:низкий | обычный | высокий | срочный\n"
                        + "цена>=500   вес<3   (операторы < <= = >= >)\n"
                        + "тег:срочно\n"
                        + "архив:да | нет | все\n\n"
                        + "Пример: книга статус:в_пути цена>=500 архив:все");
    }

    // ---------------------------------------------------------------- массовые операции

    private void showBulkMenu() {
        Set<String> ids = adapter.selectedIds();
        if (ids.isEmpty()) {
            message("Отметьте заказы флажками (или долгим нажатием)");
            return;
        }

        String[] actions = {"В архив", "Восстановить", "Изменить статус", "Добавить тег", "Удалить тег"};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Массовая операция · " + ids.size() + " шт.")
                .setItems(actions, (dialog, which) -> {
                    switch (which) {
                        case 0 -> executeBulk(ids, ApiModels.BulkAction.ARCHIVE, null, null);
                        case 1 -> executeBulk(ids, ApiModels.BulkAction.RESTORE, null, null);
                        case 2 -> chooseBulkStatus(ids);
                        case 3 -> askBulkTag(ids, ApiModels.BulkAction.ADD_TAG, "Добавить тег");
                        case 4 -> askBulkTag(ids, ApiModels.BulkAction.REMOVE_TAG, "Удалить тег");
                        default -> { }
                    }
                })
                .show();
    }

    private void chooseBulkStatus(Set<String> ids) {
        ApiModels.DeliveryStatus[] statuses = ApiModels.DeliveryStatus.values();
        String[] labels = Arrays.stream(statuses).map(UiText::status).toArray(String[]::new);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Новый статус (переход проверит сервер)")
                .setItems(labels, (dialog, which) ->
                        executeBulk(ids, ApiModels.BulkAction.SET_STATUS, statuses[which], null))
                .show();
    }

    private void askBulkTag(Set<String> ids, ApiModels.BulkAction action, String title) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Например, срочно");
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Применить", (dialog, which) -> {
                    String tag = text(input).trim();
                    if (tag.isEmpty()) {
                        message("Введите тег");
                        return;
                    }
                    executeBulk(ids, action, null, tag);
                })
                .show();
    }

    private void executeBulk(Set<String> ids,
                             ApiModels.BulkAction action,
                             @Nullable ApiModels.DeliveryStatus status,
                             @Nullable String tag) {
        ApiModels.BulkRequest request = new ApiModels.BulkRequest();
        request.ids = new LinkedHashSet<>(ids);
        request.action = action;
        request.status = status;
        request.tag = tag;

        swipe.setRefreshing(true);
        enqueue(
                api().secureApi().bulk(request),
                result -> {
                    swipe.setRefreshing(false);
                    adapter.clearSelection();
                    showBulkResult(result);
                    load();
                },
                failure -> {
                    swipe.setRefreshing(false);
                    errorDialog("Массовая операция не выполнена", failure);
                }
        );
    }

    /** Показывает количество успешных операций и ошибки по отдельным заказам. */
    private void showBulkResult(@Nullable ApiModels.BulkResult result) {
        if (result == null) {
            message("Операция завершена");
            return;
        }
        int failed = result.failures == null ? 0 : result.failures.size();
        StringBuilder text = new StringBuilder()
                .append("Запрошено: ").append(result.requested)
                .append("\nУспешно: ").append(result.succeeded)
                .append("\nОшибок: ").append(failed);
        if (failed > 0) {
            text.append("\n");
            result.failures.stream().limit(10).forEach(f -> text.append("\n• ").append(f.message));
            if (failed > 10) text.append("\n…и ещё ").append(failed - 10);
        }
        errorDialog("Результат массовой операции", text.toString());
    }

    // ---------------------------------------------------------------- CSV

    private void chooseImportMode() {
        String[] modes = {"Только новые заказы", "Обновлять существующие по номеру заказа"};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Режим импорта CSV")
                .setItems(modes, (dialog, which) -> {
                    pendingImportMode = which == 0
                            ? ApiModels.ImportMode.CREATE_ONLY
                            : ApiModels.ImportMode.UPSERT_BY_ORDER_NUMBER;
                    openCsv.launch(new String[]{"text/csv", "text/comma-separated-values", "text/plain",
                            "application/vnd.ms-excel", "application/octet-stream"});
                })
                .show();
    }

    /** Копирование файла выполняется в фоновом потоке; сетевой вызов — асинхронно через Retrofit. */
    private void previewImport(Uri uri) {
        swipe.setRefreshing(true);
        new Thread(() -> {
            try {
                File file = FileTransferUtil.copyCsvToCache(this, uri);
                runOnUiThread(() -> enqueue(
                        api().secureApi().previewImport(pendingImportMode, csvPart(file)),
                        preview -> {
                            swipe.setRefreshing(false);
                            showImportPreview(file, preview);
                        },
                        failure -> {
                            swipe.setRefreshing(false);
                            //noinspection ResultOfMethodCallIgnored
                            file.delete();
                            errorDialog("Ошибка проверки CSV", failure);
                        }
                ));
            } catch (IOException ex) {
                runOnUiThread(() -> {
                    swipe.setRefreshing(false);
                    errorDialog("Не удалось открыть CSV", ex.getMessage());
                });
            }
        }, "delivery-csv-import").start();
    }

    private void showImportPreview(File file, @Nullable ApiModels.ImportPreview preview) {
        if (preview == null) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            errorDialog("Импорт CSV", "Сервер не вернул результат проверки");
            return;
        }

        StringBuilder text = new StringBuilder()
                .append("Строк: ").append(preview.totalRows)
                .append("\nКорректных: ").append(preview.validRows)
                .append("\nОшибочных: ").append(preview.invalidRows);

        if (preview.issues != null && !preview.issues.isEmpty()) {
            text.append("\n\nОшибки:");
            preview.issues.stream().limit(15).forEach(issue -> text.append("\n• строка ")
                    .append(issue.row).append(": ")
                    .append(issue.field == null ? "" : issue.field + " — ")
                    .append(issue.message));
            if (preview.issues.size() > 15) text.append("\n…и ещё ").append(preview.issues.size() - 15);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle("Предварительная проверка CSV")
                .setMessage(text.toString())
                .setCancelable(false);

        if (preview.invalidRows == 0 && preview.validRows > 0) {
            text.append("\n\nИмпортировать ").append(preview.validRows).append(" стр.?");
            builder.setMessage(text.toString())
                    .setNegativeButton("Отмена", (d, w) -> deleteQuietly(file))
                    .setPositiveButton("Импортировать", (d, w) -> applyImport(file));
        } else {
            text.append("\n\nИсправьте файл и повторите импорт.");
            builder.setMessage(text.toString())
                    .setPositiveButton("Понятно", (d, w) -> deleteQuietly(file));
        }
        builder.show();
    }

    private void applyImport(File file) {
        swipe.setRefreshing(true);
        enqueue(
                api().secureApi().applyImport(pendingImportMode, csvPart(file)),
                result -> {
                    swipe.setRefreshing(false);
                    deleteQuietly(file);
                    if (result != null) {
                        errorDialog("Импорт завершён", "Создано: " + result.created
                                + "\nОбновлено: " + result.updated
                                + "\nПропущено: " + result.skipped);
                    } else {
                        message("Импорт завершён");
                    }
                    page = 0;
                    load();
                },
                failure -> {
                    swipe.setRefreshing(false);
                    deleteQuietly(file);
                    errorDialog("Импорт не выполнен", failure);
                }
        );
    }

    /** Экспорт учитывает текущий фильтр и сохраняется в файл, выбранный через SAF. */
    private void exportTo(Uri uri) {
        swipe.setRefreshing(true);
        enqueue(
                api().secureApi().exportOrders(query),
                body -> {
                    if (body == null) {
                        swipe.setRefreshing(false);
                        errorDialog("Экспорт", "Сервер не вернул CSV");
                        return;
                    }
                    new Thread(() -> {
                        try {
                            FileTransferUtil.writeResponse(this, uri, body);
                            runOnUiThread(() -> {
                                swipe.setRefreshing(false);
                                message("CSV сохранён");
                            });
                        } catch (IOException ex) {
                            runOnUiThread(() -> {
                                swipe.setRefreshing(false);
                                errorDialog("Экспорт не выполнен", ex.getMessage());
                            });
                        } finally {
                            body.close();
                        }
                    }, "delivery-csv-export").start();
                },
                failure -> {
                    swipe.setRefreshing(false);
                    errorDialog("Экспорт не выполнен", failure);
                }
        );
    }

    private static MultipartBody.Part csvPart(File file) {
        RequestBody body = RequestBody.create(file, CSV);
        return MultipartBody.Part.createFormData("file", "orders.csv", body);
    }

    private static void deleteQuietly(File file) {
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    private static String text(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }
}
