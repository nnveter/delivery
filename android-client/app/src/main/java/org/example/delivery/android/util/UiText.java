package org.example.delivery.android.util;

import org.example.delivery.android.model.ApiModels;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Единая локализация технических enum-кодов backend для Android UI.
 *
 * <p>JSON enum-коды остаются без изменений, русские названия задаются только на уровне
 * интерфейса. Подписи совпадают с web-интерфейсом КР №3.</p>
 */
public final class UiText {
    private UiText() {
    }

    public static String role(ApiModels.Role role) {
        if (role == null) return "—";
        return switch (role) {
            case ADMIN -> "Администратор";
            case DISPATCHER -> "Диспетчер";
            case VIEWER -> "Наблюдатель";
        };
    }

    public static String roles(Collection<ApiModels.Role> roles) {
        if (roles == null || roles.isEmpty()) return "—";
        return roles.stream().map(UiText::role).collect(Collectors.joining(", "));
    }

    public static String status(ApiModels.DeliveryStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case CREATED -> "Создан";
            case CONFIRMED -> "Подтверждён";
            case ASSIGNED_TO_COURIER -> "Назначен курьеру";
            case PICKED_UP -> "Забран курьером";
            case IN_TRANSIT -> "В пути";
            case DELIVERED -> "Доставлен";
            case CANCELLED -> "Отменён";
        };
    }

    public static String priority(ApiModels.PriorityLevel priority) {
        if (priority == null) return "—";
        return switch (priority) {
            case NOT_APPLICABLE -> "Не применяется";
            case LOW -> "Низкий";
            case NORMAL -> "Обычный";
            case HIGH -> "Высокий";
            case URGENT -> "Срочный";
        };
    }

    /** Локализует строковый код статуса из аналитики; неизвестный код возвращается как есть. */
    public static String statusCode(String code) {
        try {
            return status(ApiModels.DeliveryStatus.valueOf(code));
        } catch (RuntimeException ex) {
            return code == null ? "—" : code;
        }
    }

    /** Локализует строковый код приоритета из аналитики; неизвестный код возвращается как есть. */
    public static String priorityCode(String code) {
        try {
            return priority(ApiModels.PriorityLevel.valueOf(code));
        } catch (RuntimeException ex) {
            return code == null ? "—" : code;
        }
    }

    /** Денежная сумма: 2 знака, без лишних нулей, неразрывный пробел перед знаком рубля. */
    public static String money(BigDecimal value) {
        if (value == null) return "—";
        return plain(value) + "\u00A0₽";
    }

    /** Вес в килограммах без лишних нулей. */
    public static String weight(BigDecimal value) {
        if (value == null) return "—";
        return plain(value) + "\u00A0кг";
    }

    /** Число без лишних нулей после запятой, округление до сотых. */
    public static String plain(BigDecimal value) {
        if (value == null) return "";
        BigDecimal normalized = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        if (normalized.scale() < 0) normalized = normalized.setScale(0);
        return normalized.toPlainString();
    }

    public static String yesNo(boolean value) {
        return value ? "Да" : "Нет";
    }

    /** ISO-время сервера (2026-12-10T12:34:56.789Z) в компактном виде «2026-12-10 12:34». */
    public static String dateTime(String iso) {
        if (iso == null || iso.isBlank()) return "—";
        String value = iso.replace('T', ' ');
        int dot = value.indexOf('.');
        if (dot > 0) value = value.substring(0, dot);
        if (value.endsWith("Z")) value = value.substring(0, value.length() - 1);
        // Секунды для интерфейса не нужны.
        if (value.length() >= 16) value = value.substring(0, 16);
        return value;
    }

    public static String client(ApiModels.Client client) {
        if (client == null) return "—";
        String name = client.fullName == null ? "" : client.fullName;
        String phone = client.phone == null ? "" : " · " + client.phone;
        return name + phone + (client.active ? "" : " (неактивен)");
    }

    public static String auditEvent(String eventType) {
        if (eventType == null) return "—";
        if (eventType.startsWith("ORDER_BULK_")) {
            return "Массовая операция: " + eventType.substring("ORDER_BULK_".length()).toLowerCase(Locale.ROOT);
        }
        return switch (eventType) {
            case "LOGIN_SUCCESS" -> "Успешный вход";
            case "LOGIN_FAILED" -> "Неудачный вход";
            case "LOGOUT" -> "Выход";
            case "REFRESH_REUSE_DETECTED" -> "Повторное использование refresh-токена";
            case "PASSWORD_CHANGED" -> "Смена пароля";
            case "INITIAL_PASSWORD_CHANGED" -> "Установка постоянного пароля";
            case "ORDER_CREATED" -> "Создание заказа";
            case "ORDER_UPDATED" -> "Изменение заказа";
            case "ORDER_ARCHIVED" -> "Архивирование заказа";
            case "ORDER_RESTORED" -> "Восстановление заказа";
            case "ORDER_PERMANENTLY_DELETED" -> "Окончательное удаление заказа";
            case "ORDER_CSV_IMPORTED" -> "Импорт CSV";
            case "ORDER_CSV_EXPORTED" -> "Экспорт CSV";
            case "NOTE_CREATED" -> "Новый комментарий";
            case "NOTE_UPDATED" -> "Изменение комментария";
            case "NOTE_DELETED" -> "Удаление комментария";
            case "CLIENT_CREATED" -> "Создание клиента";
            case "CLIENT_UPDATED" -> "Изменение клиента";
            case "CLIENT_ACTIVATED" -> "Клиент включён";
            case "CLIENT_DEACTIVATED" -> "Клиент отключён";
            case "USER_CREATED" -> "Создание пользователя";
            case "USER_UPDATED" -> "Изменение пользователя";
            case "USER_PASSWORD_RESET" -> "Сброс пароля пользователя";
            default -> eventType.toLowerCase(Locale.ROOT).replace('_', ' ');
        };
    }
}
