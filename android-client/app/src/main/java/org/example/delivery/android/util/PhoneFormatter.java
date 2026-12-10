package org.example.delivery.android.util;

/**
 * Нормализация телефона клиента под правило backend: {@code ^\+?[0-9]{10,15}$}.
 *
 * <p>Пользователь может ввести номер с пробелами, скобками и дефисами; на сервер уходит
 * только «+» и цифры. Российские номера 8XXXXXXXXXX и 10-значные приводятся к +7XXXXXXXXXX.
 * Класс не зависит от Android и покрыт unit-тестами.</p>
 */
public final class PhoneFormatter {
    private PhoneFormatter() {
    }

    public static String normalize(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        boolean plus = trimmed.startsWith("+");
        String digits = trimmed.replaceAll("\\D", "");
        if (digits.isEmpty()) return "";

        if (!plus && digits.length() == 11 && digits.startsWith("8")) {
            return "+7" + digits.substring(1);
        }
        if (!plus && digits.length() == 10 && digits.startsWith("9")) {
            return "+7" + digits;
        }
        return (plus || digits.length() == 11 && digits.startsWith("7") ? "+" : "") + digits;
    }

    public static boolean isValid(String value) {
        return value != null && value.matches("^\\+?[0-9]{10,15}$");
    }

    /** Красивый вид для российского номера: +7 999 123-45-67; прочие номера без изменений. */
    public static String display(String value) {
        String normalized = normalize(value);
        if (normalized.matches("^\\+7\\d{10}$")) {
            String d = normalized.substring(2);
            return "+7 " + d.substring(0, 3) + " " + d.substring(3, 6) + "-" + d.substring(6, 8) + "-" + d.substring(8);
        }
        return normalized.isEmpty() ? "—" : normalized;
    }
}
