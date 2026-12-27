package com.orangehrm.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

public class AiBookingDataTest {
    @Test
    public void generatedBookingsHaveUniqueNames() {
        AiBookingData data = new AiBookingData();
        ObjectNode first = data.booking(1);
        ObjectNode second = data.booking(1);
        assertNotEquals(first.path("firstname").asText(), second.path("firstname").asText());
        assertEquals(403, data.expectedStatus("unauthorizedDelete"));
    }

    @Test
    public void rejectsInvalidDatesAndUntrustedExpectedStatuses() throws IOException {
        ObjectNode dates = fixture();
        ((ObjectNode) dates.path("bookingTemplates").get(0)).put("checkout", "2020-01-01");
        assertThrows(IllegalArgumentException.class, () -> new AiBookingData(dates));

        ObjectNode statuses = fixture();
        ((ObjectNode) statuses.path("negativeCases")).put("unauthorizedDelete", 200);
        assertThrows(IllegalArgumentException.class, () -> new AiBookingData(statuses));
    }

    private ObjectNode fixture() throws IOException {
        try (InputStream input = AiBookingDataTest.class.getResourceAsStream("/testdata/ai-booking-data.json")) {
            return (ObjectNode) new ObjectMapper().readTree(input);
        }
    }
}
