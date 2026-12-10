package org.example.delivery.android.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** Клиентская копия PasswordPolicy backend: длина, классы символов, запрет логина. */
public class PasswordValidatorTest {
    private static final String EMAIL = "dispatcher@example.org";

    @Test
    public void acceptsStrongPassword() {
        assertNull(PasswordValidator.validate("Kurier#Route2026", EMAIL));
    }

    @Test
    public void rejectsShortPassword() {
        assertEquals("Пароль должен содержать от 12 до 128 символов",
                PasswordValidator.validate("Ab1!", EMAIL));
    }

    @Test
    public void rejectsPasswordWithoutSpecialCharacter() {
        assertNotNull(PasswordValidator.validate("Kurier2026Route", EMAIL));
    }

    @Test
    public void rejectsPasswordWithoutUpperCase() {
        assertNotNull(PasswordValidator.validate("kurier#route2026", EMAIL));
    }

    @Test
    public void rejectsPasswordContainingAccountName() {
        assertEquals("Пароль не должен содержать имя учётной записи",
                PasswordValidator.validate("My#Dispatcher2026", EMAIL));
    }
}
