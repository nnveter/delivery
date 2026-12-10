package org.example.delivery.android.util;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Клиентская проверка формы заказа. Повторяет бизнес-правила и ограничения OrderRequest backend,
 * чтобы пользователь видел ошибку сразу, без запроса к серверу.
 *
 * <p>Класс не зависит от Android и покрыт unit-тестами.</p>
 */
public final class OrderValidator {
    public static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");
    public static final BigDecimal MAX_WEIGHT = new BigDecimal("10000.00");
    public static final BigDecimal MAX_PRICE = new BigDecimal("10000000.00");
    public static final int MAX_TAGS = 20;
    public static final int MAX_TAG_LENGTH = 50;

    private static final Pattern ORDER_NUMBER = Pattern.compile("^[A-Za-z0-9-]{1,40}$");

    private OrderValidator() {
    }

    /** Поля формы в виде строк — так, как их ввёл пользователь. */
    public static final class Input {
        public String orderNumber;
        public String clientId;
        public String pickupAddress;
        public String deliveryAddress;
        public String weight;
        public String price;
        public String tags;
    }

    /**
     * Проверяет форму. Возвращает карту «поле → сообщение» в порядке полей формы;
     * пустая карта означает, что форма корректна.
     */
    public static Map<String, String> validate(Input input) {
        Map<String, String> errors = new LinkedHashMap<>();

        String number = trim(input.orderNumber);
        if (!number.isEmpty() && !ORDER_NUMBER.matcher(number).matches()) {
            errors.put("orderNumber", "Только латинские буквы, цифры и дефис (до 40 символов)");
        }
        if (trim(input.clientId).isEmpty()) {
            errors.put("clientId", "Выберите клиента");
        }

        String pickup = trim(input.pickupAddress);
        String delivery = trim(input.deliveryAddress);
        if (pickup.isEmpty()) errors.put("pickupAddress", "Введите адрес отправления");
        if (delivery.isEmpty()) errors.put("deliveryAddress", "Введите адрес доставки");
        if (!pickup.isEmpty() && pickup.equalsIgnoreCase(delivery)) {
            errors.put("deliveryAddress", "Адреса отправления и доставки не могут совпадать");
        }

        String weightError = amountError(input.weight, MAX_WEIGHT, "вес");
        if (weightError != null) errors.put("weight", weightError);
        String priceError = amountError(input.price, MAX_PRICE, "стоимость");
        if (priceError != null) errors.put("price", priceError);

        Set<String> tags = parseTags(input.tags);
        if (tags.size() > MAX_TAGS) {
            errors.put("tags", "Не больше " + MAX_TAGS + " тегов");
        } else if (tags.stream().anyMatch(tag -> tag.length() > MAX_TAG_LENGTH)) {
            errors.put("tags", "Тег не длиннее " + MAX_TAG_LENGTH + " символов");
        }
        return errors;
    }

    /** Разбирает число; допускает запятую как десятичный разделитель. Null — если не число. */
    public static BigDecimal parseAmount(String raw) {
        String value = trim(raw).replace(',', '.').replace(" ", "");
        if (value.isEmpty()) return null;
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Теги через запятую: пробелы обрезаются, пустые и повторы удаляются, порядок сохраняется. */
    public static Set<String> parseTags(String raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) return result;
        for (String part : raw.split(",")) {
            String value = part.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) result.add(value);
        }
        return result;
    }

    private static String amountError(String raw, BigDecimal max, String label) {
        if (trim(raw).isEmpty()) return "Введите " + label;
        BigDecimal value = parseAmount(raw);
        if (value == null) return "Введите число";
        if (value.compareTo(MIN_AMOUNT) < 0) return "Значение должно быть больше нуля";
        if (value.compareTo(max) > 0) return "Не больше " + UiText.plain(max);
        if (value.stripTrailingZeros().scale() > 2) return "Не больше двух знаков после запятой";
        return null;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
