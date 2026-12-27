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
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.SAXException;

final class EmailReport {
    private static final String DEFAULT_PROPERTIES_RESOURCE = "/properties/email.properties";

    private EmailReport() {}

    static void sendIfEnabled(Map<String, String> env, Path reportDirectory) {
        sendIfEnabled(env, reportDirectory, DEFAULT_PROPERTIES_RESOURCE);
    }

    static void sendIfEnabled(Map<String, String> env, Path reportDirectory, String propertiesResource) {
        sendIfEnabledWithConfiguration(env, reportDirectory, configuration(env, propertiesResource));
    }

    static void sendIfEnabled(Map<String, String> env, Path reportDirectory, Path propertiesFile) {
        sendIfEnabledWithConfiguration(env, reportDirectory, configuration(env, propertiesFile));
    }

    private static void sendIfEnabledWithConfiguration(Map<String, String> env, Path reportDirectory,
            Map<String, String> configValues) {
        String enabled = configValues.getOrDefault("REPORT_EMAIL_ENABLED", "false");
        if ("false".equalsIgnoreCase(enabled)) {
            return;
        }
        if (!"true".equalsIgnoreCase(enabled)) {
            throw new IllegalArgumentException("REPORT_EMAIL_ENABLED must be true or false");
        }
        Config config = Config.from(configValues);
        try {
            ReportEvidence.Summary summary = ReportEvidence.read(reportDirectory.resolve("output.xml"));
            Transport.send(message(config, summary, reportDirectory));
            System.out.println("Robot report email sent successfully.");
        } catch (MessagingException | IOException | ParserConfigurationException | SAXException e) {
            throw new IllegalStateException("Could not send Robot report email; reports remain in " + reportDirectory, e);
        }
    }

    static Map<String, String> configuration(Map<String, String> env, String propertiesResource) {
        Map<String, String> values = new HashMap<>();
        try (InputStream input = EmailReport.class.getResourceAsStream(propertiesResource)) {
            if (input != null) {
                Properties properties = new Properties();
                properties.load(input);
                properties.forEach((key, value) -> values.put(key.toString(), value.toString()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read email properties resource: " + propertiesResource, e);
        }
        values.putAll(env);
        return Map.copyOf(values);
    }

    static Map<String, String> configuration(Map<String, String> env, Path propertiesFile) {
        Map<String, String> values = new HashMap<>();
        if (Files.isRegularFile(propertiesFile)) {
            Properties properties = new Properties();
            try (InputStream input = Files.newInputStream(propertiesFile)) {
                properties.load(input);
            } catch (IOException e) {
                throw new IllegalStateException("Could not read email properties file: " + propertiesFile, e);
            }
            properties.forEach((key, value) -> values.put(key.toString(), value.toString()));
        }
        values.putAll(env);
        return Map.copyOf(values);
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
