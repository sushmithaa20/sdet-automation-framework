package com.orangehrm.reporting;

import jakarta.mail.internet.MimeMultipart;
import java.nio.file.Files;
import java.nio.file.Path;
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
    public void requiresConfigurationOnlyWhenEmailIsEnabled() throws Exception {
        Path propertiesFile = temporaryFolder.newFile("email.properties").toPath();
        EmailReport.sendIfEnabled(Map.of(), temporaryFolder.getRoot().toPath(),
                propertiesFile);
        var failure = assertThrows(IllegalArgumentException.class, () ->
                EmailReport.sendIfEnabled(Map.of("REPORT_EMAIL_ENABLED", "true"),
                        temporaryFolder.getRoot().toPath(), propertiesFile));
        assertTrue(failure.getMessage().contains("REPORT_SMTP_PORT"));
    }

    @Test
    public void loadsEmailPropertiesAndLetsEnvironmentOverrideThem() throws Exception {
        Path propertiesFile = temporaryFolder.newFile("email.properties").toPath();
        Files.writeString(propertiesFile, """
                REPORT_EMAIL_ENABLED=true
                REPORT_SMTP_HOST=smtp.properties.test
                REPORT_SMTP_PORT=587
                REPORT_SMTP_USERNAME=user
                REPORT_SMTP_PASSWORD=secret
                REPORT_EMAIL_FROM=sender@example.test
                REPORT_EMAIL_TO=recipient@example.test
                """);

        Map<String, String> values = EmailReport.configuration(
                Map.of("REPORT_SMTP_HOST", "smtp.environment.test"), propertiesFile);

        assertEquals("smtp.environment.test", values.get("REPORT_SMTP_HOST"));
        assertEquals("587", values.get("REPORT_SMTP_PORT"));
        assertEquals("recipient@example.test", values.get("REPORT_EMAIL_TO"));
    }

    @Test
    public void loadsEmailPropertiesFromTheTestClasspath() {
        Map<String, String> values = EmailReport.configuration(
                Map.of("REPORT_EMAIL_TO", "recipient@example.test"), "/properties/email.properties");

        assertEquals("recipient@example.test", values.get("REPORT_EMAIL_TO"));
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
