package org.example.delivery.android.util;

import org.example.delivery.android.model.ApiModels.DeliveryStatus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Клиентская копия правил переходов статусов (DeliveryStatus.canTransitionTo на backend).
 *
 * <pre>
 * CREATED → CONFIRMED → ASSIGNED_TO_COURIER → PICKED_UP → IN_TRANSIT → DELIVERED
 *    └──────────┴───────────────┴──→ CANCELLED
 * </pre>
 *
 * <p>Нужна только для удобства: форма предлагает лишь допустимые статусы. Окончательную
 * проверку всё равно выполняет сервер.</p>
 */
public final class StatusRules {
    private StatusRules() {
    }

    public static boolean canTransition(DeliveryStatus from, DeliveryStatus to) {
        if (from == null || to == null || from == to) return false;
        return switch (from) {
            case CREATED -> to == DeliveryStatus.CONFIRMED || to == DeliveryStatus.CANCELLED;
            case CONFIRMED -> to == DeliveryStatus.ASSIGNED_TO_COURIER || to == DeliveryStatus.CANCELLED;
            case ASSIGNED_TO_COURIER -> to == DeliveryStatus.PICKED_UP || to == DeliveryStatus.CANCELLED;
            case PICKED_UP -> to == DeliveryStatus.IN_TRANSIT;
            case IN_TRANSIT -> to == DeliveryStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    public static boolean isFinal(DeliveryStatus status) {
        return status == DeliveryStatus.DELIVERED || status == DeliveryStatus.CANCELLED;
    }

    /**
     * Статусы, которые можно выбрать в форме: текущий плюс допустимые переходы.
     * Для нового заказа (current == null) доступны все статусы — как в web-интерфейсе КР №3.
     */
    public static List<DeliveryStatus> selectable(DeliveryStatus current) {
        if (current == null) return Arrays.asList(DeliveryStatus.values());
        List<DeliveryStatus> result = new ArrayList<>();
        result.add(current);
        for (DeliveryStatus candidate : DeliveryStatus.values()) {
            if (canTransition(current, candidate)) result.add(candidate);
        }
        return result;
    }
}
