package com.orangehrm.reporting;

import io.cucumber.plugin.EventListener;
import io.cucumber.plugin.event.EmbedEvent;
import io.cucumber.plugin.event.EventPublisher;
import io.cucumber.plugin.event.HookTestStep;
import io.cucumber.plugin.event.PickleStepTestStep;
import io.cucumber.plugin.event.Result;
import io.cucumber.plugin.event.Status;
import io.cucumber.plugin.event.TestCaseFinished;
import io.cucumber.plugin.event.TestCaseStarted;
import io.cucumber.plugin.event.TestRunFinished;
import io.cucumber.plugin.event.TestRunStarted;
import io.cucumber.plugin.event.TestStep;
import io.cucumber.plugin.event.TestStepFinished;
import io.cucumber.plugin.event.TestStepStarted;
import io.cucumber.plugin.event.WriteEvent;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class RobotReportPlugin implements EventListener {
    private final List<RobotReport.Scenario> scenarios = new ArrayList<>();
    private Instant started;
    private RobotReport.Scenario scenario;
    private RobotReport.Step step;

    @Override
    public void setEventPublisher(EventPublisher publisher) {
        publisher.registerHandlerFor(TestRunStarted.class, this::runStarted);
        publisher.registerHandlerFor(TestCaseStarted.class, this::scenarioStarted);
        publisher.registerHandlerFor(TestStepStarted.class, this::stepStarted);
        publisher.registerHandlerFor(WriteEvent.class, this::write);
        publisher.registerHandlerFor(EmbedEvent.class, this::attachment);
        publisher.registerHandlerFor(TestStepFinished.class, this::stepFinished);
        publisher.registerHandlerFor(TestCaseFinished.class, this::scenarioFinished);
        publisher.registerHandlerFor(TestRunFinished.class, this::runFinished);
    }

    private void runStarted(TestRunStarted event) {
        started = event.getInstant();
    }

    private void scenarioStarted(TestCaseStarted event) {
        scenario = new RobotReport.Scenario(event.getTestCase().getName(), event.getInstant());
        scenarios.add(scenario);
    }

    private void stepStarted(TestStepStarted event) {
        TestStep testStep = event.getTestStep();
        String name;
        if (testStep instanceof PickleStepTestStep pickle) {
            name = pickle.getStep().getKeyword().trim() + " " + pickle.getStepText();
        } else if (testStep instanceof HookTestStep hook) {
            name = hook.getHookType() + " hook: " + hook.getCodeLocation();
        } else {
            name = testStep.getCodeLocation();
        }
        step = new RobotReport.Step(name, event.getInstant());
        scenario.steps.add(step);
    }

    private void write(WriteEvent event) {
        if (step == null) {
            throw new IllegalStateException("Received a Cucumber log outside a test step");
        }
        step.messages.add(new RobotReport.Message(event.getInstant(), "INFO", sanitize(event.getText())));
    }

    private void attachment(EmbedEvent event) {
        if (step != null) {
            step.messages.add(new RobotReport.Message(event.getInstant(), "INFO",
                    "Attachment (" + event.getMediaType() + ") is available in the Cucumber HTML report."));
        }
    }

    private void stepFinished(TestStepFinished event) {
        step.end = event.getInstant();
        step.status = status(event.getResult().getStatus());
        Throwable error = event.getResult().getError();
        if (error != null) {
            step.messages.add(new RobotReport.Message(event.getInstant(), "FAIL", sanitize(error.toString())));
        }
        step = null;
    }

    private void scenarioFinished(TestCaseFinished event) {
        scenario.end = event.getInstant();
        scenario.status = status(event.getResult().getStatus());
        scenario = null;
    }

    private void runFinished(TestRunFinished event) {
        Result result = event.getResult();
        String status = result == null ? "FAIL" : status(result.getStatus());
        Path directory = Path.of("target", "robot");
        RobotReport.generate(directory, scenarios, started, event.getInstant(), status);
    }

    private static String status(Status status) {
        return switch (status) {
            case PASSED -> "PASS";
            case SKIPPED -> "SKIP";
            default -> "FAIL";
        };
    }

    private static String sanitize(String text) {
        String result = text.replace("admin123", "[REDACTED]");
        String password = System.getenv("ORANGEHRM_PASSWORD");
        if (password != null && !password.isEmpty()) {
            result = result.replace(password, "[REDACTED]");
        }
        return result;
    }
}
