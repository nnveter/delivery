package org.example.delivery.android.util;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Проверка формы заказа: бизнес-правила КР №1 и ограничения OrderRequest. */
public class OrderValidatorTest {

    private static OrderValidator.Input valid() {
        OrderValidator.Input input = new OrderValidator.Input();
        input.orderNumber = "DLV-000042";
        input.clientId = "7f9c2a8e-0000-4000-8000-000000000001";
        input.pickupAddress = "Москва, ул. Тверская, 1";
        input.deliveryAddress = "Москва, пр. Мира, 10";
        input.weight = "2,5";
        input.price = "1499.90";
        input.tags = "срочно, документы";
        return input;
    }

    @Test
    public void acceptsValidOrder() {
        assertTrue(OrderValidator.validate(valid()).isEmpty());
    }

    @Test
    public void orderNumberIsOptional() {
        OrderValidator.Input input = valid();
        input.orderNumber = "  ";
        assertTrue(OrderValidator.validate(input).isEmpty());
    }

    @Test
    public void rejectsSameAddressesIgnoringCase() {
        OrderValidator.Input input = valid();
        input.deliveryAddress = "  москва, УЛ. Тверская, 1 ";
        Map<String, String> errors = OrderValidator.validate(input);
        assertEquals("Адреса отправления и доставки не могут совпадать", errors.get("deliveryAddress"));
    }

    @Test
    public void requiresClientAndAddresses() {
        OrderValidator.Input input = valid();
        input.clientId = null;
        input.pickupAddress = "";
        input.deliveryAddress = null;
        Map<String, String> errors = OrderValidator.validate(input);
        assertEquals(Arrays.asList("clientId", "pickupAddress", "deliveryAddress"),
                Arrays.asList(errors.keySet().toArray()));
    }

    @Test
    public void weightAndPriceMustBePositiveAndInRange() {
        OrderValidator.Input input = valid();
        input.weight = "0";
        input.price = "10000000.01";
        Map<String, String> errors = OrderValidator.validate(input);
        assertEquals("Значение должно быть больше нуля", errors.get("weight"));
        assertEquals("Не больше 10000000", errors.get("price"));
    }

    @Test
    public void rejectsNonNumericAndTooPreciseAmounts() {
        OrderValidator.Input input = valid();
        input.weight = "два кило";
        input.price = "10.555";
        Map<String, String> errors = OrderValidator.validate(input);
        assertEquals("Введите число", errors.get("weight"));
        assertEquals("Не больше двух знаков после запятой", errors.get("price"));
    }

    @Test
    public void rejectsInvalidOrderNumber() {
        OrderValidator.Input input = valid();
        input.orderNumber = "ЗАКАЗ 1";
        assertTrue(OrderValidator.validate(input).containsKey("orderNumber"));
    }

    @Test
    public void parsesAmountWithCommaAndSpaces() {
        assertEquals(new BigDecimal("1500.50"), OrderValidator.parseAmount(" 1 500,50 "));
        assertNull(OrderValidator.parseAmount("abc"));
    }

    @Test
    public void tagsAreTrimmedLowercasedAndDeduplicated() {
        Set<String> tags = OrderValidator.parseTags(" Срочно, документы,,срочно ,  ");
        assertEquals(Arrays.asList("срочно", "документы"), Arrays.asList(tags.toArray()));
    }
}
