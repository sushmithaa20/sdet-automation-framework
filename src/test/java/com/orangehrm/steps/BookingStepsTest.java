package com.orangehrm.steps;

import org.junit.Test;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class BookingStepsTest {
    private final BookingSteps steps = new BookingSteps();

    @Test
    public void rejectsInvalidTemplateNames() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> steps.create("booking1", "unknown"));
        assertTrue(error.getMessage().contains("template <number>"));
        assertThrows(IllegalArgumentException.class,
                () -> steps.create("booking1", "template 999999999999999999999"));
    }

    @Test
    public void rejectsUnsupportedUpdateFieldsAndInvalidPrices() {
        assertThrows(IllegalArgumentException.class, () -> steps.update("name", "booking1", "399"));
        assertThrows(IllegalArgumentException.class, () -> steps.update("price", "booking1", "not a number"));
    }

    @Test
    public void rejectsUnsupportedNegativeRequestsAndOutcomes() {
        assertThrows(IllegalArgumentException.class, () -> steps.unknownBooking("unknown booking", "accepted"));
        assertThrows(IllegalArgumentException.class, () -> steps.unknownBooking("other", "rejected"));
        assertThrows(IllegalArgumentException.class, () -> steps.unauthorizedRequest("other", "rejected"));
        assertThrows(IllegalArgumentException.class, () -> steps.malformedJson("other", "rejected"));
    }
}
