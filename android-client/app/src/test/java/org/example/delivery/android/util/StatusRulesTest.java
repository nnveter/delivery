package org.example.delivery.android.util;

import org.example.delivery.android.model.ApiModels.DeliveryStatus;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Клиентские правила переходов статусов совпадают с DeliveryStatus.canTransitionTo backend. */
public class StatusRulesTest {
    @Test
    public void allowsForwardStepAndEarlyCancel() {
        assertTrue(StatusRules.canTransition(DeliveryStatus.CREATED, DeliveryStatus.CONFIRMED));
        assertTrue(StatusRules.canTransition(DeliveryStatus.ASSIGNED_TO_COURIER, DeliveryStatus.CANCELLED));
        assertTrue(StatusRules.canTransition(DeliveryStatus.IN_TRANSIT, DeliveryStatus.DELIVERED));
    }

    @Test
    public void forbidsSkippingBackwardsAndLateCancel() {
        assertFalse(StatusRules.canTransition(DeliveryStatus.CREATED, DeliveryStatus.DELIVERED));
        assertFalse(StatusRules.canTransition(DeliveryStatus.IN_TRANSIT, DeliveryStatus.CONFIRMED));
        assertFalse(StatusRules.canTransition(DeliveryStatus.PICKED_UP, DeliveryStatus.CANCELLED));
        assertFalse(StatusRules.canTransition(DeliveryStatus.DELIVERED, DeliveryStatus.CANCELLED));
    }

    @Test
    public void selectableContainsCurrentAndAllowedTargets() {
        assertEquals(Arrays.asList(DeliveryStatus.CONFIRMED, DeliveryStatus.ASSIGNED_TO_COURIER, DeliveryStatus.CANCELLED),
                StatusRules.selectable(DeliveryStatus.CONFIRMED));
        assertEquals(Collections.singletonList(DeliveryStatus.DELIVERED),
                StatusRules.selectable(DeliveryStatus.DELIVERED));
        assertEquals(DeliveryStatus.values().length, StatusRules.selectable(null).size());
    }
}
