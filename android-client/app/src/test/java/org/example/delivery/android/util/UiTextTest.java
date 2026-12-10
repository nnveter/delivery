package org.example.delivery.android.util;

import org.example.delivery.android.model.ApiModels;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.EnumSet;

import static org.junit.Assert.assertEquals;

/** Преобразование enum-кодов, чисел и дат backend в текст для интерфейса. */
public class UiTextTest {
    @Test
    public void localizesRoles() {
        assertEquals("Диспетчер", UiText.role(ApiModels.Role.DISPATCHER));
        assertEquals("Наблюдатель, Администратор",
                UiText.roles(EnumSet.of(ApiModels.Role.VIEWER, ApiModels.Role.ADMIN)));
    }

    @Test
    public void localizesEveryStatus() {
        assertEquals("Создан", UiText.status(ApiModels.DeliveryStatus.CREATED));
        assertEquals("Назначен курьеру", UiText.status(ApiModels.DeliveryStatus.ASSIGNED_TO_COURIER));
        assertEquals("В пути", UiText.status(ApiModels.DeliveryStatus.IN_TRANSIT));
        assertEquals("Отменён", UiText.status(ApiModels.DeliveryStatus.CANCELLED));
        assertEquals("—", UiText.status(null));
    }

    @Test
    public void localizesPriorityAndAnalyticsCodes() {
        assertEquals("Срочный", UiText.priority(ApiModels.PriorityLevel.URGENT));
        assertEquals("Не применяется", UiText.priorityCode("NOT_APPLICABLE"));
        assertEquals("Доставлен", UiText.statusCode("DELIVERED"));
        // Неизвестный код из новой версии backend не роняет экран.
        assertEquals("LOST", UiText.statusCode("LOST"));
    }

    @Test
    public void formatsMoneyAndWeightWithoutRedundantZeroes() {
        assertEquals("1500\u00A0₽", UiText.money(new BigDecimal("1500.00")));
        assertEquals("1499.9\u00A0₽", UiText.money(new BigDecimal("1499.90")));
        assertEquals("2.5\u00A0кг", UiText.weight(new BigDecimal("2.50")));
        assertEquals("1000\u00A0кг", UiText.weight(new BigDecimal("1E+3")));
    }

    @Test
    public void formatsServerInstant() {
        assertEquals("2026-12-10 14:05", UiText.dateTime("2026-12-10T14:05:33.123456Z"));
        assertEquals("—", UiText.dateTime(null));
    }

    @Test
    public void localizesAuditEvents() {
        assertEquals("Архивирование заказа", UiText.auditEvent("ORDER_ARCHIVED"));
        assertEquals("Массовая операция: set_status", UiText.auditEvent("ORDER_BULK_SET_STATUS"));
    }
}
