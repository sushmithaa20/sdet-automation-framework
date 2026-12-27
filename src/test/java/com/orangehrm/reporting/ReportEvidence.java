package com.orangehrm.reporting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

final class ReportEvidence {
    private ReportEvidence() {}

    static Summary read(Path output) throws IOException, ParserConfigurationException, SAXException {
        if (!Files.isRegularFile(output)) {
            throw new IOException("Robot output.xml is missing; run the Cucumber suite first.");
        }
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Element root = factory.newDocumentBuilder().parse(output.toFile()).getDocumentElement();
        if (!"robot".equals(root.getTagName())) {
            throw new IOException("Not a Robot output.xml report");
        }
        NodeList tests = root.getElementsByTagName("test");
        int passed = 0;
        int failed = 0;
        int skipped = 0;
        List<Failure> failures = new ArrayList<>();
        for (int i = 0; i < tests.getLength(); i++) {
            Element test = (Element) tests.item(i);
            String status = status(test);
            switch (status) {
                case "PASS" -> passed++;
                case "SKIP" -> skipped++;
                case "FAIL" -> {
                    failed++;
                    List<FailedStep> steps = new ArrayList<>();
                    for (Element keyword : children(test, "kw")) {
                        if ("FAIL".equals(status(keyword))) {
                            List<String> messages = new ArrayList<>();
                            for (Element msg : children(keyword, "msg")) {
                                String text = msg.getTextContent();
                                messages.add(msg.getAttribute("level") + ": "
                                        + (text.length() <= 4000 ? text : text.substring(0, 4000) + " [truncated]"));
                            }
                            steps.add(new FailedStep(keyword.getAttribute("name"), messages));
                        }
                    }
                    failures.add(new Failure(test.getAttribute("name"), steps));
                }
                default -> throw new IOException("Unexpected scenario status: " + status);
            }
        }
        return new Summary(passed, failed, skipped, failures);
    }

    private static String status(Element parent) throws IOException {
        List<Element> statuses = children(parent, "status");
        if (statuses.size() != 1) {
            throw new IOException("Expected exactly one status for " + parent.getTagName());
        }
        return statuses.get(0).getAttribute("status");
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> result = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node instanceof Element element && name.equals(element.getTagName())) {
                result.add(element);
            }
        }
        return result;
    }

    record Summary(int passed, int failed, int skipped, List<Failure> failures) {}
    record Failure(String scenario, List<FailedStep> failedSteps) {}
    record FailedStep(String step, List<String> messages) {}
}
