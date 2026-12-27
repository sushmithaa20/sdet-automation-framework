package com.orangehrm.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.orangehrm.api.AiBookingData;
import com.orangehrm.api.BookingClient;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BookingSteps {
    private static final Pattern TEMPLATE = Pattern.compile("template\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, Integer> ids = new HashMap<>();
    private final Map<String, ObjectNode> original = new HashMap<>();
    private final Map<String, ObjectNode> current = new HashMap<>();
    private final List<Integer> created = new ArrayList<>();
    private BookingClient client;
    private AiBookingData data;
    private String token;
    private Scenario scenario;

    @Before("@api_Automation_TestCase")
    public void setUp(Scenario scenario) {
        this.scenario = scenario;
        client = new BookingClient(System.getProperty("booking.baseUrl", "https://restful-booker.herokuapp.com"));
    }

    @Given("AI-generated booking data is validated")
    public void validateData() {
        data = new AiBookingData();
        data.writeArtifact(Path.of("target", "ai-data", "ai-booking-data.json"));
        scenario.log("Validated AI-generated booking templates, dates and negative expectations");
    }

    @Given("user authenticates with the booking API")
    public void authenticate() {
        ObjectNode credentials = json.createObjectNode();
        credentials.put("username", System.getenv().getOrDefault("BOOKER_USERNAME", "admin"));
        credentials.put("password", System.getenv().getOrDefault("BOOKER_PASSWORD", "password123"));
        HttpResponse<String> response = client.send("POST", "/auth", credentials.toString(), null);
        assertEquals("Authentication HTTP status", 200, response.statusCode());
        JsonNode tokenNode = client.parse(response).path("token");
        assertTrue("Authentication response must contain a token",
                tokenNode.isTextual() && !tokenNode.asText().isBlank());
        token = tokenNode.asText();
        scenario.log("POST /auth returned 200 and a token (value omitted)");
    }

    @When("user creates booking {string} from {string}")
    public void create(String alias, String templateName) {
        if (ids.containsKey(alias)) {
            throw new IllegalArgumentException("Booking alias already exists: " + alias);
        }
        Matcher match = TEMPLATE.matcher(templateName.trim());
        if (!match.matches()) {
            throw new IllegalArgumentException("Booking template must have the format 'template <number>': "
                    + templateName);
        }
        final int template;
        try {
            template = Integer.parseInt(match.group(1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Booking template number is too large: " + templateName, e);
        }
        ObjectNode booking = data.booking(template);
        scenario.log("Template " + template + " request data for " + alias + ":\n" + booking.toPrettyString());
        HttpResponse<String> response = client.send("POST", "/booking", booking.toString(), null);
        assertEquals("Create HTTP status", 200, response.statusCode());
        JsonNode result = client.parse(response);
        JsonNode id = result.path("bookingid");
        assertTrue("Create response must contain a positive booking ID", id.isIntegralNumber() && id.asInt() > 0);
        int bookingId = id.asInt();
        created.add(bookingId);
        ids.put(alias, bookingId);
        original.put(alias, booking.deepCopy());
        current.put(alias, booking.deepCopy());
        JsonNode actual = result.path("booking");
        scenario.log("Create response data for " + alias + ":\n" + actual.toPrettyString());
        assertEquals("Create response booking details", booking, actual);
        scenario.log("Created " + alias + " with HTTP 200; response details match request");
    }

    @Then("user verifies the booking {string} has its {string} details")
    public void verify(String alias, String version) {
        ObjectNode expected = switch (version) {
            case "original" -> original.get(alias);
            case "current" -> current.get(alias);
            default -> throw new IllegalArgumentException("Unsupported booking details: " + version);
        };
        if (expected == null) {
            throw new IllegalArgumentException("Unknown booking alias: " + alias);
        }
        scenario.log("Expected " + version + " data for " + alias + ":\n" + expected.toPrettyString());
        HttpResponse<String> response = client.send("GET", "/booking/" + id(alias), null, null);
        assertEquals("Retrieve HTTP status", 200, response.statusCode());
        JsonNode actual = client.parse(response);
        scenario.log("Actual data returned for " + alias + ":\n" + actual.toPrettyString());
        assertEquals("Retrieved booking details for " + alias, expected, actual);
        scenario.log("GET " + alias + " returned 200 and matched " + version + " details");
    }

    @When("user updates the {string} of booking {string} to {string}")
    public void update(String field, String alias, String value) {
        if (!"price".equalsIgnoreCase(field.trim())) {
            throw new IllegalArgumentException("Only the booking price can be updated: " + field);
        }
        final int price;
        try {
            price = Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Booking price must be an integer: " + value, e);
        }
        ObjectNode updated = current.get(alias);
        if (updated == null) {
            throw new IllegalArgumentException("Unknown booking alias: " + alias);
        }
        updated = updated.deepCopy();
        updated.put("totalprice", price);
        HttpResponse<String> response = client.send("PUT", "/booking/" + id(alias), updated.toString(), token);
        assertEquals("Update HTTP status", 200, response.statusCode());
        assertEquals("Update response details", updated, client.parse(response));
        current.put(alias, updated);
        scenario.log("Updated " + alias + " with HTTP 200 and verified response details");
    }

    @When("user deletes booking {string}")
    public void delete(String alias) {
        int id = id(alias);
        HttpResponse<String> response = client.send("DELETE", "/booking/" + id, null, token);
        assertEquals("Delete HTTP status", 201, response.statusCode());
        created.remove(Integer.valueOf(id));
        scenario.log("Deleted " + alias + " with HTTP 201");
    }

    @Then("user verifies the booking {string} is no longer found")
    public void verifyDeleted(String alias) {
        assertEquals("Deleted booking must return 404", 404,
                client.send("GET", "/booking/" + id(alias), null, null).statusCode());
        scenario.log("Verified deleted " + alias + " returns HTTP 404");
    }

    @Then("an {string} request is {string}")
    public void unknownBooking(String request, String outcome) {
        requireRejected(outcome);
        if (!"unknown booking".equalsIgnoreCase(request.trim())) {
            throw new IllegalArgumentException("Unsupported negative request: " + request);
        }
        assertEquals("Unknown booking HTTP status", data.expectedStatus("unknownBooking"),
                client.send("GET", "/booking/0", null, null).statusCode());
        scenario.log("Unknown booking returned HTTP 404");
    }

    @Then("an {string} is {string}")
    public void unauthorizedRequest(String request, String outcome) {
        requireRejected(outcome);
        switch (request.trim().toLowerCase(Locale.ROOT)) {
            case "unauthorized booking update" -> unauthorizedUpdate();
            case "unauthorized booking deletion" -> unauthorizedDelete();
            default -> throw new IllegalArgumentException("Unsupported authorization scenario: " + request);
        }
    }

    private void unauthorizedUpdate() {
        ObjectNode attemptedUpdate = current.get("booking1");
        if (attemptedUpdate == null) {
            throw new IllegalArgumentException("Unknown booking alias: booking1");
        }
        attemptedUpdate = attemptedUpdate.deepCopy();
        attemptedUpdate.put("totalprice", attemptedUpdate.path("totalprice").asInt() == 399 ? 400 : 399);
        assertEquals("Unauthorized update HTTP status", data.expectedStatus("unauthorizedUpdate"),
                client.send("PUT", "/booking/" + id("booking1"), attemptedUpdate.toString(), null)
                        .statusCode());
        scenario.log("Unauthenticated PUT returned HTTP 403");
    }

    private void unauthorizedDelete() {
        assertEquals("Unauthorized deletion HTTP status", data.expectedStatus("unauthorizedDelete"),
                client.send("DELETE", "/booking/" + id("booking1"), null, null).statusCode());
        scenario.log("Unauthenticated DELETE returned HTTP 403");
    }

    @Then("{string} is {string}")
    public void malformedJson(String request, String outcome) {
        requireRejected(outcome);
        if (!"malformed booking JSON".equalsIgnoreCase(request.trim())) {
            throw new IllegalArgumentException("Unsupported invalid-data scenario: " + request);
        }
        assertEquals("Malformed JSON HTTP status", data.expectedStatus("malformedJson"),
                client.send("POST", "/booking", "{\"firstname\":", null).statusCode());
        scenario.log("Malformed JSON returned HTTP 400");
    }

    private void requireRejected(String outcome) {
        if (!"rejected".equalsIgnoreCase(outcome.trim())) {
            throw new IllegalArgumentException("Only a rejected outcome is supported: " + outcome);
        }
    }

    private int id(String alias) {
        Integer id = ids.get(alias);
        if (id == null) {
            throw new IllegalArgumentException("Unknown booking alias: " + alias);
        }
        return id;
    }

    @After("@api_Automation_TestCase")
    public void cleanUp() {
        List<String> failures = new ArrayList<>();
        for (int id : created) {
            try {
                int status = client.send("DELETE", "/booking/" + id, null, token).statusCode();
                if (status != 201 && status != 404) {
                    failures.add("booking " + id + " returned HTTP " + status);
                }
            } catch (RuntimeException e) {
                failures.add("booking " + id + ": " + e.getMessage());
            }
        }
        if (!failures.isEmpty()) {
            throw new AssertionError("Booking cleanup failed: " + String.join("; ", failures));
        }
        if (!created.isEmpty()) {
            scenario.log("Cleaned up " + created.size() + " booking(s)");
        }
    }
}
