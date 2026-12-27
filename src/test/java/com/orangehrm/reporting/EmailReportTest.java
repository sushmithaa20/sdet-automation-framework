package com.orangehrm.reporting;

import jakarta.mail.internet.MimeMultipart;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class EmailReportTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void buildsHtmlCountsAndAttachesBothRobotReports() throws Exception {
        var directory = temporaryFolder.newFolder().toPath();
        Files.writeString(directory.resolve("report.html"), "summary");
        Files.writeString(directory.resolve("log.html"), "details");
        var config = new EmailReport.Config("smtp.example.test", 587, "user", "secret",
                "sender@example.test", "recipient@example.test");

        var message = EmailReport.message(config, new ReportEvidence.Summary(1, 1, 1, List.of()), directory);
        assertEquals("Automation results: 1 passed, 1 failed", message.getSubject());
        var parts = (MimeMultipart) message.getContent();
        assertEquals(3, parts.getCount());
        String body = (String) parts.getBodyPart(0).getContent();
        assertTrue(body.contains("Passed: 1"));
        assertTrue(body.contains("Failed: 1"));
        assertTrue(body.contains("Skipped: 1"));
        assertEquals("report.html", parts.getBodyPart(1).getFileName());
        assertEquals("log.html", parts.getBodyPart(2).getFileName());
        assertEquals("true", message.getSession().getProperty("mail.smtp.starttls.required"));
    }

    @Test
    public void requiresConfigurationOnlyWhenEmailIsEnabled() {
        EmailReport.sendIfEnabled(Map.of(), temporaryFolder.getRoot().toPath());
        var failure = assertThrows(IllegalArgumentException.class, () ->
                EmailReport.sendIfEnabled(Map.of("REPORT_EMAIL_ENABLED", "true"),
                        temporaryFolder.getRoot().toPath()));
        assertTrue(failure.getMessage().contains("REPORT_SMTP_PORT"));
    }

    @Test
    public void rejectsInvalidSenderBeforeSending() {
        var config = new EmailReport.Config("smtp.example.test", 587, "user", "secret",
                "not-an-address", "recipient@example.test");
        assertThrows(jakarta.mail.internet.AddressException.class,
                () -> EmailReport.message(config, new ReportEvidence.Summary(0, 0, 0, List.of()),
                        temporaryFolder.getRoot().toPath()));
    }
}
