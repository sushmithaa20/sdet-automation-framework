package com.orangehrm.mobile;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

public class AppiumServiceManagerTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void reusesExternalServerWithoutStoppingItAndRecordsLogLimitation() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/wd/hub/status", exchange -> {
            byte[] body = "{\"value\":{\"ready\":true,\"build\":{\"version\":\"2.0\"}}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            var manager = new AppiumServiceManager(temporaryFolder.newFolder("output").toPath());
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/wd/hub";
            assertTrue(manager.ensureRunning(url).contains("Reusing existing Appium"));
            manager.stopOwned();
            assertTrue(manager.ensureRunning(url).contains("Using Appium"));
            var archive = temporaryFolder.newFolder("archive").toPath();
            manager.copyLogsTo(archive);
            String log = Files.readString(archive.resolve("appium.log"));
            assertTrue(log.contains("not stopped"));
            assertTrue(log.contains("server output is unavailable"));
            var nextArchive = temporaryFolder.newFolder("next-archive").toPath();
            manager.copyLogsTo(nextArchive);
            assertFalse(Files.exists(nextArchive.resolve("appium.log")));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void refusesToReplaceAnUnrelatedService() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/status", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        try {
            var manager = new AppiumServiceManager(temporaryFolder.newFolder("output").toPath());
            var error = assertThrows(IllegalStateException.class, () ->
                    manager.ensureRunning("http://127.0.0.1:" + server.getAddress().getPort()));
            assertTrue(error.getCause().getMessage().contains("HTTP 404"));
            manager.stopOwned();
            var archive = temporaryFolder.newFolder("archive").toPath();
            manager.copyLogsTo(archive);
            assertTrue(Files.readString(archive.resolve("appium.log")).contains("HTTP 404"));
        } finally {
            server.stop(0);
        }
    }
}
