package com.orangehrm.mobile;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AppiumLifecycleIntegrationTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void failedScenarioArchivesExternalServerNoticeWithoutStoppingIt() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/status", exchange -> {
            byte[] body = "{\"value\":{\"ready\":true,\"build\":{\"version\":\"2.0\"}}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            Path work = temporaryFolder.newFolder("external").toPath();
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            runScenario(work, url, "a failing archive scenario with a screenshot", 1);
            String log = Files.readString(archive(work).resolve("appium.log"));
            assertTrue(log.contains("server output is unavailable"));
            assertEquals(200, HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create(url + "/status")).GET().build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void startsAndStopsRealAppiumAndArchivesItsOutput() throws Exception {
        Assume.assumeTrue("Enable with -Dappium.integration=true when Appium is installed",
                Boolean.getBoolean("appium.integration"));
        assertOwnedRun("owned-pass", "a passing archive scenario", 0, "127.0.0.1", "");
        assertOwnedRun("owned-fail", "a failing archive scenario with a screenshot", 1, "localhost", "/wd/hub");
    }

    @Test
    public void archivesStartupFailureWithoutDisturbingAnUnrelatedService() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/status", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        try {
            Path work = temporaryFolder.newFolder("startup-failure").toPath();
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            runScenario(work, url, "a passing archive scenario", 1);
            assertTrue(Files.readString(archive(work).resolve("appium.log")).contains("HTTP 404"));
            assertEquals(404, HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create(url + "/status")).GET().build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
        } finally {
            server.stop(0);
        }
    }

    private void assertOwnedRun(String folder, String step, int expectedExit, String host, String basePath)
            throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        Path work = temporaryFolder.newFolder(folder).toPath();
        String url = "http://" + host + ":" + port + basePath;
        runScenario(work, url, step, expectedExit);
        String log = Files.readString(archive(work).resolve("appium.log"));
        assertTrue("Real Appium startup output must be archived", log.contains("Appium"));
        assertTrue("Status request must be included", log.contains("/status"));
        assertThrowsConnection(url);
    }

    private static void runScenario(Path work, String url, String step, int expectedExit) throws Exception {
        Path feature = work.resolve("appium.feature");
        Files.writeString(feature, """
                @mobile_Automation_TestCase
                Feature: Appium lifecycle
                  Scenario: Lifecycle without a device
                    Given %s
                """.formatted(step));
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        ProcessBuilder builder = new ProcessBuilder(java, "-Dcucumber.features=" + feature,
                "-Dcucumber.glue=com.orangehrm.steps,com.orangehrm.reporting.fixture",
                "-Dcucumber.filter.tags=@mobile_Automation_TestCase", "-Dmobile.serverUrl=" + url,
                "-cp", classpath, "org.junit.runner.JUnitCore", "com.orangehrm.runner.EmployeeTest")
                .directory(work.toFile()).redirectErrorStream(true);
        builder.environment().remove("REPORT_EMAIL_ENABLED");
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(output, expectedExit, process.waitFor());
    }

    private static Path archive(Path work) throws Exception {
        try (Stream<Path> paths = Files.list(work.resolve("src/test/resources/reports"))) {
            List<Path> archives = paths.toList();
            assertEquals(1, archives.size());
            return archives.get(0);
        }
    }

    private static void assertThrowsConnection(String url) {
        org.junit.Assert.assertThrows(java.io.IOException.class, () -> HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(url + "/status")).GET().build(),
                HttpResponse.BodyHandlers.discarding()));
    }
}
