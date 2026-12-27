package com.orangehrm.reporting;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.SAXException;

final class EmailReport {
    private EmailReport() {}

    static void sendIfEnabled(Map<String, String> env, Path reportDirectory) {
        String enabled = env.getOrDefault("REPORT_EMAIL_ENABLED", "false");
        if ("false".equalsIgnoreCase(enabled)) {
            return;
        }
        if (!"true".equalsIgnoreCase(enabled)) {
            throw new IllegalArgumentException("REPORT_EMAIL_ENABLED must be true or false");
        }
        Config config = Config.from(env);
        try {
            ReportEvidence.Summary summary = ReportEvidence.read(reportDirectory.resolve("output.xml"));
            Transport.send(message(config, summary, reportDirectory));
            System.out.println("Robot report email sent successfully.");
        } catch (MessagingException | IOException | ParserConfigurationException | SAXException e) {
            throw new IllegalStateException("Could not send Robot report email; reports remain in " + reportDirectory, e);
        }
    }

    static MimeMessage message(Config config, ReportEvidence.Summary counts, Path reportDirectory)
            throws MessagingException, IOException {
        Properties properties = new Properties();
        properties.setProperty("mail.smtp.host", config.host());
        properties.setProperty("mail.smtp.port", Integer.toString(config.port()));
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.starttls.enable", "true");
        properties.setProperty("mail.smtp.starttls.required", "true");
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        properties.setProperty("mail.smtp.connectiontimeout", "10000");
        properties.setProperty("mail.smtp.timeout", "10000");
        properties.setProperty("mail.smtp.writetimeout", "10000");
        Session session = Session.getInstance(properties, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(config.username(), config.password());
            }
        });
        MimeMessage message = new MimeMessage(session);
        InternetAddress sender = new InternetAddress(config.from(), true);
        sender.validate();
        message.setFrom(sender);
        InternetAddress[] recipients = InternetAddress.parse(config.to(), true);
        if (recipients.length == 0) {
            throw new IllegalArgumentException("REPORT_EMAIL_TO must include at least one recipient");
        }
        for (InternetAddress recipient : recipients) {
            recipient.validate();
        }
        message.setRecipients(Message.RecipientType.TO, recipients);
        int passed = counts.passed();
        int failed = counts.failed();
        int skipped = counts.skipped();
        message.setSubject("Automation results: " + passed + " passed, " + failed + " failed", "UTF-8");
        MimeMultipart parts = new MimeMultipart();
        MimeBodyPart summary = new MimeBodyPart();
        summary.setContent("<html><body><h2>Automation run summary</h2><p>Passed: " + passed
                + "<br>Failed: " + failed + "<br>Skipped: " + skipped
                + "</p><p>Robot summary and detailed keyword log are attached.</p></body></html>", "text/html; charset=UTF-8");
        parts.addBodyPart(summary);
        for (String filename : List.of("report.html", "log.html")) {
            MimeBodyPart attachment = new MimeBodyPart();
            attachment.attachFile(reportDirectory.resolve(filename).toFile());
            parts.addBodyPart(attachment);
        }
        message.setContent(parts);
        message.saveChanges();
        return message;
    }

    record Config(String host, int port, String username, String password, String from, String to) {
        static Config from(Map<String, String> env) {
            String portValue = required(env, "REPORT_SMTP_PORT");
            final int port;
            try {
                port = Integer.parseInt(portValue);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("REPORT_SMTP_PORT must be a valid port number", e);
            }
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("REPORT_SMTP_PORT must be between 1 and 65535");
            }
            return new Config(required(env, "REPORT_SMTP_HOST"), port, required(env, "REPORT_SMTP_USERNAME"),
                    required(env, "REPORT_SMTP_PASSWORD"), required(env, "REPORT_EMAIL_FROM"),
                    required(env, "REPORT_EMAIL_TO"));
        }

        private static String required(Map<String, String> env, String key) {
            String value = env.get(key);
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(key + " is required when email reporting is enabled");
            }
            return value;
        }
    }
}
