package com.orangehrm.reporting;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import org.robotframework.RobotFramework;

final class RobotReport {
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd HH:mm:ss.SSS").withZone(ZoneOffset.UTC);

    private RobotReport() {}

    static Path archive(Path robotDirectory, Path cucumberDirectory, Path archiveRoot, Instant timestamp, ZoneId zone) {
        try {
            Files.createDirectories(archiveRoot);
            String name = DateTimeFormatter.ofPattern("dd_MM_yyyy_HH_mm_ss").withZone(zone).format(timestamp);
            Path archive;
            int suffix = 0;
            while (true) {
                archive = archiveRoot.resolve(suffix == 0 ? name : name + "_" + suffix);
                try {
                    Files.createDirectory(archive);
                    break;
                } catch (FileAlreadyExistsException e) {
                    suffix++;
                }
            }
            for (String file : List.of("output.xml", "log.html", "report.html", "cucumber-output.xml")) {
                Files.copy(robotDirectory.resolve(file), archive.resolve(file));
            }
            for (String file : List.of("cucumber-report.html", "cucumber-report.json")) {
                Files.copy(cucumberDirectory.resolve(file), archive.resolve(file));
            }
            System.out.println("Archived reports: " + archive.toAbsolutePath());
            return archive;
        } catch (IOException e) {
            throw new IllegalStateException("Could not archive reports under " + archiveRoot, e);
        }
    }

    static void generate(Path directory, List<Scenario> scenarios, Instant start, Instant end, String status) {
        try {
            Files.createDirectories(directory);
            Path input = directory.resolve("cucumber-output.xml").toAbsolutePath();
            try (OutputStream output = Files.newOutputStream(input)) {
                writeXml(output, scenarios, start, end, status);
            }
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String robotJar = Path.of(RobotFramework.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI()).toString();
            Process process = new ProcessBuilder(java, "-cp", robotJar, "org.robotframework.RobotFramework",
                    "rebot", "--nostatusrc", "--outputdir", directory.toAbsolutePath().toString(),
                    "--output", "output.xml", "--log", "log.html", "--report", "report.html",
                    input.toString()).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalStateException(
                        "Rebot report generation failed with exit code " + exitCode + ": " + output);
            }
            System.out.print(output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Rebot report generation was interrupted", e);
        } catch (IOException | XMLStreamException | java.net.URISyntaxException e) {
            throw new IllegalStateException("Could not generate Robot report", e);
        }
    }

    private static void writeXml(OutputStream output, List<Scenario> scenarios, Instant start,
                                 Instant end, String suiteStatus) throws XMLStreamException {
        XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(output, "UTF-8");
        xml.writeStartDocument("UTF-8", "1.0");
        xml.writeStartElement("robot");
        xml.writeAttribute("generator", "Robot 4.1.2 (Cucumber adapter)");
        xml.writeStartElement("suite");
        xml.writeAttribute("id", "s1");
        xml.writeAttribute("name", "OrangeHRM Cucumber");
        for (int i = 0; i < scenarios.size(); i++) {
            Scenario scenario = scenarios.get(i);
            xml.writeStartElement("test");
            xml.writeAttribute("id", "s1-t" + (i + 1));
            xml.writeAttribute("name", scenario.name);
            for (Step step : scenario.steps) {
                xml.writeStartElement("kw");
                xml.writeAttribute("name", step.name);
                for (Message message : step.messages) {
                    xml.writeStartElement("msg");
                    xml.writeAttribute("timestamp", TIMESTAMP.format(message.time()));
                    xml.writeAttribute("level", message.level());
                    xml.writeCharacters(message.text());
                    xml.writeEndElement();
                }
                writeStatus(xml, step.status, step.start, step.end);
                xml.writeEndElement();
            }
            writeStatus(xml, scenario.status, scenario.start, scenario.end);
            xml.writeEndElement();
        }
        writeStatus(xml, suiteStatus, start, end);
        xml.writeEndElement();
        xml.writeEndElement();
        xml.writeEndDocument();
        xml.close();
    }

    private static void writeStatus(XMLStreamWriter xml, String status, Instant start, Instant end)
            throws XMLStreamException {
        xml.writeEmptyElement("status");
        xml.writeAttribute("status", status);
        xml.writeAttribute("starttime", TIMESTAMP.format(start));
        xml.writeAttribute("endtime", TIMESTAMP.format(end));
    }

    static final class Scenario {
        final String name;
        final Instant start;
        final List<Step> steps = new ArrayList<>();
        Instant end;
        String status;

        Scenario(String name, Instant start) {
            this.name = name;
            this.start = start;
        }
    }

    static final class Step {
        final String name;
        final Instant start;
        final List<Message> messages = new ArrayList<>();
        Instant end;
        String status;

        Step(String name, Instant start) {
            this.name = name;
            this.start = start;
        }
    }

    record Message(Instant time, String level, String text) {}
}
