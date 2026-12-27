package com.orangehrm.mobile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.appium.java_client.service.local.AppiumDriverLocalService;
import io.appium.java_client.service.local.AppiumServiceBuilder;
import io.appium.java_client.service.local.flags.GeneralServerFlag;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AppiumServiceManager {
    private static final AppiumServiceManager RUN = new AppiumServiceManager(Path.of("target"));
    private final Path outputRoot;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final Map<URI, Entry> entries = new LinkedHashMap<>();
    private Path logDirectory;

    public AppiumServiceManager(Path outputRoot) {
        this.outputRoot = outputRoot;
    }

    public static AppiumServiceManager currentRun() {
        return RUN;
    }

    public synchronized String ensureRunning(String address) {
        URI uri = serverUri(address);
        Entry previous = entries.get(uri);
        if (previous != null) {
            if (!previous.ready || !isReady(uri)) {
                throw new IllegalStateException("Appium is no longer ready at " + uri
                        + "; see " + previous.log.toAbsolutePath());
            }
            return "Using Appium at " + uri;
        }

        Path log = createLog();
        Entry entry = new Entry(log);
        entries.put(uri, entry);
        try {
            if (isReady(uri)) {
                Files.writeString(log, "An existing Appium server at " + uri
                        + " was reused and was not stopped by this framework.\n"
                        + "Its server output is unavailable because it was started outside this run.\n");
                entry.ready = true;
                return "Reusing existing Appium at " + uri + "; external server output is unavailable";
            }
            if (!isLocalHttp(uri)) {
                throw new IllegalStateException("Cannot automatically start a remote or HTTPS Appium server: " + uri);
            }
            entry.server = startLocal(uri, log);
            if (!isReady(uri)) {
                throw new IllegalStateException("Started Appium is not ready at " + uri);
            }
            entry.ready = true;
            return "Started Appium at " + uri + "; log: " + log.toAbsolutePath();
        } catch (IOException e) {
            throw new IllegalStateException("Could not write Appium log " + log.toAbsolutePath(), e);
        } catch (RuntimeException e) {
            try {
                Files.writeString(log, "\nAppium setup failed: " + e.getMessage() + "\n",
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException logFailure) {
                e.addSuppressed(logFailure);
            }
            throw new IllegalStateException("Appium setup failed for " + uri
                    + "; see " + log.toAbsolutePath(), e);
        }
    }

    public synchronized void stopOwned() {
        IllegalStateException failure = null;
        for (Entry entry : entries.values()) {
            if (entry.server == null) {
                continue;
            }
            try {
                entry.server.close();
                entry.server = null;
            } catch (RuntimeException e) {
                if (failure == null) {
                    failure = new IllegalStateException("Could not stop framework-owned Appium", e);
                } else {
                    failure.addSuppressed(e);
                }
            } finally {
                entry.ready = false;
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public synchronized void copyLogsTo(Path archive) {
        try {
            for (Entry entry : entries.values()) {
                Files.copy(entry.log, archive.resolve(entry.log.getFileName()));
            }
            if (entries.values().stream().anyMatch(entry -> entry.server != null)) {
                throw new IllegalStateException("Appium logs were archived, but a framework-owned server may still be running");
            }
            entries.clear();
            logDirectory = null;
        } catch (IOException e) {
            throw new IllegalStateException("Could not archive Appium logs to " + archive, e);
        }
    }

    private Path createLog() {
        try {
            if (logDirectory == null) {
                Files.createDirectories(outputRoot);
                logDirectory = Files.createTempDirectory(outputRoot, "appium-run-");
            }
            String name = entries.isEmpty() ? "appium.log" : "appium-" + (entries.size() + 1) + ".log";
            return Files.createFile(logDirectory.resolve(name));
        } catch (IOException e) {
            throw new IllegalStateException("Could not create Appium run log under " + outputRoot, e);
        }
    }

    private boolean isReady(URI uri) {
        URI status = URI.create(uri.toString() + "/status");
        HttpRequest request = HttpRequest.newBuilder(status).timeout(Duration.ofSeconds(3)).GET().build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Appium status endpoint returned HTTP " + response.statusCode());
            }
            JsonNode value = json.readTree(response.body()).path("value");
            if (!value.path("ready").isBoolean() || !value.path("build").path("version").isTextual()) {
                throw new IllegalStateException("Endpoint did not return a valid Appium status");
            }
            if (!value.path("ready").asBoolean()) {
                throw new IllegalStateException("Appium server is running but not ready at " + uri);
            }
            return true;
        } catch (ConnectException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Appium status check interrupted", e);
        } catch (IOException e) {
            throw new IllegalStateException("Could not check Appium status at " + uri, e);
        }
    }

    private static URI serverUri(String address) {
        URI uri = URI.create(address);
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null
                || uri.getPort() == 0 || uri.getPort() > 65535) {
            throw new IllegalArgumentException("Appium server URL must be an HTTP(S) URL without credentials or query");
        }
        String normalized = uri.toString().replaceAll("/+$", "");
        return URI.create(normalized);
    }

    private static boolean isLocalHttp(URI uri) {
        return "http".equalsIgnoreCase(uri.getScheme())
                && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
    }

    private static OwnedServer startLocal(URI uri, Path log) throws IOException {
        int port = uri.getPort() < 0 ? 80 : uri.getPort();
        AppiumServiceBuilder builder = new AppiumServiceBuilder().withIPAddress("127.0.0.1").usingPort(port)
                .withArgument(GeneralServerFlag.LOG_NO_COLORS);
        if (uri.getPath() != null && !uri.getPath().isEmpty()) {
            builder.withArgument(GeneralServerFlag.BASEPATH, uri.getPath());
        }
        AppiumDriverLocalService service = AppiumDriverLocalService.buildService(builder);
        OutputStream output = Files.newOutputStream(log, StandardOpenOption.TRUNCATE_EXISTING);
        service.clearOutPutStreams();
        service.addOutPutStream(output);
        try {
            service.start();
            return new OwnedServer(service, output);
        } catch (RuntimeException e) {
            try {
                service.stop();
            } catch (RuntimeException stopFailure) {
                e.addSuppressed(stopFailure);
            }
            try {
                output.close();
            } catch (IOException closeFailure) {
                e.addSuppressed(closeFailure);
            }
            throw e;
        }
    }

    private static final class Entry {
        private final Path log;
        private OwnedServer server;
        private boolean ready;

        private Entry(Path log) {
            this.log = log;
        }
    }

    private record OwnedServer(AppiumDriverLocalService service, OutputStream output) {
        void close() {
            RuntimeException failure = null;
            try {
                service.stop();
            } catch (RuntimeException e) {
                failure = e;
            }
            try {
                output.close();
            } catch (IOException e) {
                if (failure == null) {
                    failure = new IllegalStateException("Could not close Appium log", e);
                } else {
                    failure.addSuppressed(e);
                }
            }
            if (failure != null) {
                throw failure;
            }
        }
    }
}
