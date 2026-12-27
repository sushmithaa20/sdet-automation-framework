package com.orangehrm.reporting;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ReportArchiveIntegrationTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void archivesFinalizedReportsForPassedAndFailedScenarios() throws Exception {
        Path work = temporaryFolder.newFolder("run").toPath();
        Path feature = work.resolve("archive.feature");
        Files.writeString(feature, """
                Feature: Archive evidence
                  Scenario: Passing
                    Given a passing archive scenario
                  Scenario: Failing
                    Given a failing archive scenario with a screenshot
                """);
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        ProcessBuilder builder = new ProcessBuilder(java,
                "-Dcucumber.features=" + feature,
                "-Dcucumber.glue=com.orangehrm.reporting.fixture",
                "-cp", classpath, "org.junit.runner.JUnitCore", "com.orangehrm.runner.EmployeeTest")
                .directory(work.toFile()).redirectErrorStream(true);
        builder.environment().remove("REPORT_EMAIL_ENABLED");
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(output, 1, process.waitFor());

        Path root = work.resolve("src/test/resources/reports");
        List<Path> archives;
        try (Stream<Path> paths = Files.list(root)) {
            archives = paths.toList();
        }
        assertEquals(output, 1, archives.size());
        Path archive = archives.get(0);
        assertTrue(archive.getFileName().toString().matches("\\d{2}_\\d{2}_\\d{4}_\\d{2}_\\d{2}_\\d{2}"));
        for (String name : List.of("report.html", "log.html", "output.xml", "cucumber-output.xml")) {
            assertEquals(Files.readString(work.resolve("target/robot").resolve(name)), Files.readString(archive.resolve(name)));
        }
        for (String name : List.of("cucumber-report.html", "cucumber-report.json")) {
            assertEquals(Files.readString(work.resolve("target").resolve(name)), Files.readString(archive.resolve(name)));
        }
        String html = Files.readString(archive.resolve("cucumber-report.html"));
        assertTrue("Cucumber HTML should be finalized", html.toLowerCase().contains("</html>"));
        assertTrue("Screenshot must be included in HTML", html.contains("iVBORw0KGgoAAAANSUhEUg"));
        String json = Files.readString(archive.resolve("cucumber-report.json"));
        assertTrue(new ObjectMapper().readTree(json).isArray());
        assertTrue("Screenshot must be included", json.contains("iVBORw0KGgoAAAANSUhEUg"));
        ReportEvidence.Summary summary = ReportEvidence.read(archive.resolve("output.xml"));
        assertEquals(1, summary.passed());
        assertEquals(1, summary.failed());

        process = builder.start();
        output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(output, 1, process.waitFor());
        try (Stream<Path> paths = Files.list(root)) {
            assertEquals("Both runs must be archived", 2, paths.count());
        }
        assertEquals("The first report must not change after a rerun", html,
                Files.readString(archive.resolve("cucumber-report.html")));
    }
}
