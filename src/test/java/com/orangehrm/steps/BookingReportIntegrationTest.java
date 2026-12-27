package com.orangehrm.steps;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BookingReportIntegrationTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();
    private final ObjectMapper json = new ObjectMapper();

    @Test
    public void reportsTemplateAndExpectedAndActualDetailsOnPassAndMismatch() throws Exception {
        Path work = temporaryFolder.newFolder("booking-report").toPath();
        Path feature = work.resolve("booking.feature");
        Files.writeString(feature, """
                @api_Automation_TestCase
                Feature: Booking report
                  Scenario: Booking details
                    Given AI-generated booking data is validated
                    When user creates booking "booking1" from "template 1"
                    Then user verifies the booking "booking1" has its "original" details
                """);
        AtomicReference<ObjectNode> created = new AtomicReference<>();
        AtomicBoolean mismatch = new AtomicBoolean();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/booking", exchange -> handleBooking(exchange, created, mismatch));
        server.start();
        try {
            runScenario(work, feature, server.getAddress().getPort(), 0);
            ObjectNode firstBooking = created.get();
            assertReport(work, firstBooking, firstBooking);

            mismatch.set(true);
            runScenario(work, feature, server.getAddress().getPort(), 1);
            ObjectNode secondBooking = created.get();
            ObjectNode changed = secondBooking.deepCopy();
            changed.put("totalprice", changed.path("totalprice").asInt() + 1);
            assertReport(work, secondBooking, changed);
        } finally {
            server.stop(0);
        }
    }

    private void handleBooking(HttpExchange exchange, AtomicReference<ObjectNode> created,
                               AtomicBoolean mismatch) throws IOException {
        String response;
        int status;
        switch (exchange.getRequestMethod()) {
            case "POST" -> {
                ObjectNode booking = (ObjectNode) json.readTree(exchange.getRequestBody());
                created.set(booking);
                ObjectNode result = json.createObjectNode();
                result.put("bookingid", 123);
                result.set("booking", booking);
                response = result.toString();
                status = 200;
            }
            case "GET" -> {
                ObjectNode booking = created.get().deepCopy();
                if (mismatch.get()) {
                    booking.put("totalprice", booking.path("totalprice").asInt() + 1);
                }
                response = booking.toString();
                status = 200;
            }
            case "DELETE" -> {
                response = "Deleted";
                status = 201;
            }
            default -> throw new IllegalStateException("Unexpected HTTP method: " + exchange.getRequestMethod());
        }
        byte[] body = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }

    private void runScenario(Path work, Path feature, int port, int expectedExit) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        ProcessBuilder builder = new ProcessBuilder(java, "-Dcucumber.features=" + feature,
                "-Dbooking.baseUrl=http://127.0.0.1:" + port, "-cp", classpath,
                "org.junit.runner.JUnitCore", "com.orangehrm.runner.EmployeeTest")
                .directory(work.toFile()).redirectErrorStream(true);
        builder.environment().remove("REPORT_EMAIL_ENABLED");
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(output, expectedExit, process.waitFor());
    }

    private void assertReport(Path work, JsonNode expected, JsonNode actual) throws Exception {
        var document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(work.resolve("target/robot/output.xml").toFile());
        NodeList keywords = document.getElementsByTagName("kw");
        Element create = keyword(keywords, "user creates booking");
        Element verify = keyword(keywords, "user verifies the booking");
        assertEquals(expected, loggedJson(create, "Template 1 request data for booking1:"));
        assertEquals(expected, loggedJson(create, "Create response data for booking1:"));
        assertEquals(expected, loggedJson(verify, "Expected original data for booking1:"));
        assertEquals(actual, loggedJson(verify, "Actual data returned for booking1:"));
        assertTrue(expected.path("firstname").asText().startsWith("Avery"));
    }

    private static Element keyword(NodeList keywords, String name) {
        for (int i = 0; i < keywords.getLength(); i++) {
            Element keyword = (Element) keywords.item(i);
            if (keyword.getAttribute("name").contains(name)) {
                return keyword;
            }
        }
        throw new AssertionError("Keyword not found: " + name);
    }

    private JsonNode loggedJson(Element keyword, String prefix) throws IOException {
        NodeList messages = keyword.getElementsByTagName("msg");
        for (int i = 0; i < messages.getLength(); i++) {
            String message = messages.item(i).getTextContent();
            if (message.startsWith(prefix + "\n")) {
                return json.readTree(message.substring(prefix.length() + 1));
            }
        }
        throw new AssertionError("Report message not found: " + prefix);
    }
}
