package org.example.delivery.android.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Нормализация телефона клиента под правило backend ^\+?[0-9]{10,15}$. */
public class PhoneFormatterTest {
    @Test
    public void normalizesRussianNumbers() {
        assertEquals("+79991234567", PhoneFormatter.normalize("8 (999) 123-45-67"));
        assertEquals("+79991234567", PhoneFormatter.normalize("+7 999 123 45 67"));
        assertEquals("+79991234567", PhoneFormatter.normalize("9991234567"));
        assertEquals("+79991234567", PhoneFormatter.normalize("79991234567"));
    }

    @Test
    public void validatesAgainstBackendRule() {
        assertTrue(PhoneFormatter.isValid("+79991234567"));
        assertTrue(PhoneFormatter.isValid("4951234567"));
        assertFalse(PhoneFormatter.isValid("+7-999-123"));
        assertFalse(PhoneFormatter.isValid(PhoneFormatter.normalize("abc")));
    }

    @Test
    public void displaysRussianNumberReadably() {
        assertEquals("+7 999 123-45-67", PhoneFormatter.display("89991234567"));
        assertEquals("—", PhoneFormatter.display(null));
    }
}
