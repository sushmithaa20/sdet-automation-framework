package com.orangehrm.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;

public final class AiBookingData {
    private static final Map<String, Integer> NEGATIVE_CASES = Map.of(
            "unknownBooking", 404, "unauthorizedUpdate", 403,
            "unauthorizedDelete", 403, "malformedJson", 400);
    private final JsonNode data;
    private final ObjectMapper json = new ObjectMapper();

    public AiBookingData() {
        this(load());
    }

    AiBookingData(JsonNode data) {
        this.data = data;
        if (data == null || !data.isObject()) {
            throw new IllegalArgumentException("AI booking data must be a JSON object");
        }
        validate();
    }

    private static JsonNode load() {
        try (InputStream input = AiBookingData.class.getResourceAsStream("/testdata/ai-booking-data.json")) {
            if (input == null) {
                throw new IllegalStateException("AI booking data file is missing");
            }
            return new ObjectMapper().readTree(input);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read AI booking data", e);
        }
    }

    private void validate() {
        JsonNode templates = data.path("bookingTemplates");
        if (!templates.isArray() || templates.size() < 2) {
            throw new IllegalArgumentException("AI data requires at least two booking templates");
        }
        for (JsonNode template : templates) {
            for (String field : new String[]{"firstname", "lastname", "checkin", "checkout", "additionalneeds"}) {
                if (!template.path(field).isTextual() || template.path(field).asText().isBlank()) {
                    throw new IllegalArgumentException("Invalid AI booking field: " + field);
                }
            }
            if (!template.path("totalprice").isIntegralNumber() || template.path("totalprice").asInt() <= 0
                    || !template.path("depositpaid").isBoolean()) {
                throw new IllegalArgumentException("Invalid AI booking price or deposit");
            }
            try {
                if (!LocalDate.parse(template.path("checkout").asText())
                        .isAfter(LocalDate.parse(template.path("checkin").asText()))) {
                    throw new IllegalArgumentException("Checkout must be after checkin");
                }
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid AI booking date", e);
            }
        }
        JsonNode negative = data.path("negativeCases");
        if (!negative.isObject() || negative.size() != NEGATIVE_CASES.size()) {
            throw new IllegalArgumentException("AI negative cases are incomplete");
        }
        NEGATIVE_CASES.forEach((name, status) -> {
            if (!negative.path(name).isIntegralNumber() || negative.path(name).asInt() != status) {
                throw new IllegalArgumentException("Invalid expected status for AI case: " + name);
            }
        });
    }

    public int expectedStatus(String name) {
        if (!NEGATIVE_CASES.containsKey(name)) {
            throw new IllegalArgumentException("Unknown negative case: " + name);
        }

        return data.path("negativeCases").path(name).asInt();
    }

    public void writeArtifact(Path path) {
        try {
            Files.createDirectories(path.getParent());
            json.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), data);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot save validated AI data artifact: " + path, e);
        }
    }

    public ObjectNode booking(int templateNumber) {
        JsonNode templates = data.path("bookingTemplates");
        if (templateNumber < 1 || templateNumber > templates.size()) {
            throw new IllegalArgumentException("Invalid booking template: " + templateNumber);
        }
        JsonNode template = templates.get(templateNumber - 1);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        ObjectNode booking = json.createObjectNode();
        booking.put("firstname", template.path("firstname").asText() + suffix);
        booking.put("lastname", template.path("lastname").asText() + suffix);
        booking.put("totalprice", template.path("totalprice").asInt());
        booking.put("depositpaid", template.path("depositpaid").asBoolean());
        ObjectNode dates = booking.putObject("bookingdates");
        dates.put("checkin", template.path("checkin").asText());
        dates.put("checkout", template.path("checkout").asText());
        booking.put("additionalneeds", template.path("additionalneeds").asText());
        return booking;
    }
}
