package com.orangehrm.reporting.fixture;

import io.cucumber.java.Scenario;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import java.util.Base64;

public class ArchiveSteps {
    @Given("a passing archive scenario")
    public void pass() {}

    @Given("a failing archive scenario with a screenshot")
    public void fail() {
        throw new AssertionError("Intentional archive test failure");
    }

    @After
    public void attachScreenshotOnFailure(Scenario scenario) {
        if (!scenario.isFailed()) {
            return;
        }
        byte[] image = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lFcAAAAASUVORK5CYII=");
        scenario.attach(image, "image/png", "screenshot");
    }
}
