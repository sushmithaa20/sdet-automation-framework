package com.orangehrm.reporting;

import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RobotReportTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void rebotRendersStepLogsAndFailureStatuses() throws Exception {
        Instant start = Instant.parse("2026-01-01T10:00:00Z");
        Instant end = start.plusSeconds(1);
        RobotReport.Scenario scenario = new RobotReport.Scenario("Scenario & validation", start);
        RobotReport.Step failed = new RobotReport.Step("When an action fails", start);
        failed.messages.add(new RobotReport.Message(start, "INFO", "Clicked <save>"));
        failed.messages.add(new RobotReport.Message(end, "FAIL", "Expected result missing"));
        failed.status = "FAIL";
        failed.end = end;
        scenario.steps.add(failed);
        RobotReport.Step skipped = new RobotReport.Step("Then a later step is skipped", end);
        skipped.status = "SKIP";
        skipped.end = end;
        scenario.steps.add(skipped);
        scenario.status = "FAIL";
        scenario.end = end;

        var directory = temporaryFolder.newFolder().toPath();
        RobotReport.generate(directory, List.of(scenario), start, end, "FAIL");

        assertTrue(Files.size(directory.resolve("log.html")) > 0);
        assertTrue(Files.size(directory.resolve("report.html")) > 0);
        Document xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(directory.resolve("output.xml").toFile());
        Element test = (Element) xml.getElementsByTagName("test").item(0);
        assertEquals("Scenario & validation", test.getAttribute("name"));
        Element firstStep = (Element) test.getElementsByTagName("kw").item(0);
        assertEquals("When an action fails", firstStep.getAttribute("name"));
        assertEquals("Clicked <save>", firstStep.getElementsByTagName("msg").item(0).getTextContent());
        assertEquals("FAIL", ((Element) firstStep.getElementsByTagName("status").item(0)).getAttribute("status"));
        Element secondStep = (Element) test.getElementsByTagName("kw").item(1);
        assertEquals("SKIP", ((Element) secondStep.getElementsByTagName("status").item(0)).getAttribute("status"));
    }
}
