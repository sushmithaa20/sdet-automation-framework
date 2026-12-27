package com.orangehrm.reporting;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ReportArchiveTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void preservesAllReportsAndAvoidsSameSecondCollisions() throws Exception {
        Path robot = temporaryFolder.newFolder("robot").toPath();
        Path cucumber = temporaryFolder.newFolder("cucumber").toPath();
        Path archives = temporaryFolder.getRoot().toPath().resolve("archives");
        List<String> robotFiles = List.of("output.xml", "log.html", "report.html", "cucumber-output.xml");
        List<String> cucumberFiles = List.of("cucumber-report.html", "cucumber-report.json");
        for (String file : robotFiles) {
            Files.writeString(robot.resolve(file), "first " + file);
        }
        for (String file : cucumberFiles) {
            Files.writeString(cucumber.resolve(file), "first " + file + " attachment-data");
        }
        Instant time = Instant.parse("2026-12-27T12:10:35Z");
        Path first = RobotReport.archive(robot, cucumber, archives, time, ZoneOffset.UTC);
        Files.writeString(cucumber.resolve("cucumber-report.html"), "second report");
        Path second = RobotReport.archive(robot, cucumber, archives, time, ZoneOffset.UTC);

        assertEquals("27_12_2026_12_10_35", first.getFileName().toString());
        assertEquals("27_12_2026_12_10_35_1", second.getFileName().toString());
        for (String file : robotFiles) {
            assertEquals("first " + file, Files.readString(first.resolve(file)));
            assertEquals(Files.readString(first.resolve(file)), Files.readString(second.resolve(file)));
        }
        assertEquals("first cucumber-report.html attachment-data", Files.readString(first.resolve("cucumber-report.html")));
        assertEquals("second report", Files.readString(second.resolve("cucumber-report.html")));
        assertEquals("first cucumber-report.json attachment-data", Files.readString(second.resolve("cucumber-report.json")));
    }

    @Test
    public void missingReportFailsExplicitly() throws Exception {
        Path root = temporaryFolder.newFolder().toPath();
        IllegalStateException error = assertThrows(IllegalStateException.class, () ->
                RobotReport.archive(root, root, root.resolve("archives"), Instant.now(), ZoneOffset.UTC));
        assertTrue(error.getMessage().contains("Could not archive reports"));
    }
}
