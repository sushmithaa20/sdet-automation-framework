package com.orangehrm.steps;

import com.orangehrm.desktop.WindowsCalculator;
import com.orangehrm.desktop.WindowsNotepad;
import com.orangehrm.mobile.AppiumServiceManager;
import io.appium.java_client.windows.WindowsDriver;
import io.appium.java_client.windows.options.WindowsOptions;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.openqa.selenium.OutputType;
import static org.junit.Assert.assertEquals;

public class DesktopSteps {
    private WindowsDriver calculatorDriver;
    private WindowsDriver notepadDriver;
    private WindowsCalculator calculator;
    private WindowsNotepad notepad;
    private Scenario scenario;
    private final List<String> results = new ArrayList<>();
    private Path summaryPath;
    private String summary;

    @Before("@desktop_Automation_TestCase")
    public void setUp(Scenario scenario) {
        this.scenario = scenario;
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
            throw new IllegalStateException("Desktop scenario requires Windows with WinAppDriver running");
        }
        scenario.log(AppiumServiceManager.currentRun().ensureRunning(
                System.getProperty("desktop.serverUrl", "http://127.0.0.1:4723")));
    }

    @Given("user launches Windows Calculator")
    public void launchCalculator() {
        WindowsOptions options = new WindowsOptions();
        options.setApp(System.getProperty("desktop.calculatorApp",
                "Microsoft.WindowsCalculator_8wekyb3d8bbwe!App"));
        calculatorDriver = new WindowsDriver(serverUrl(), options);
        calculator = new WindowsCalculator(calculatorDriver);
        scenario.log("Launched Windows Calculator");
    }

    @When("user performs desktop calculations:")
    public void calculate(DataTable table) {
        for (Map<String, String> row : table.asMaps()) {
            String actual = calculator.calculate(row.get("left"), row.get("operator"), row.get("right"));
            assertEquals("Calculator result", row.get("expected"), actual);
            String result = row.get("left") + " " + row.get("operator") + " " + row.get("right") + " = " + actual;
            results.add(result);
            scenario.log("Validated calculation: " + result);
        }
    }

    @When("user saves the calculation summary in Notepad with timestamp")
    public void saveSummary() {
        if (results.isEmpty()) {
            throw new IllegalStateException("No calculator results were captured");
        }
        summary = "Calculator results\n" + String.join("\n", results) + "\n";
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        summaryPath = Path.of("target", "desktop-results", "calculations-" + timestamp + ".txt").toAbsolutePath();
        WindowsOptions options = new WindowsOptions();
        options.setApp(System.getProperty("desktop.notepadApp", "notepad.exe"));
        notepadDriver = new WindowsDriver(serverUrl(), options);
        notepad = new WindowsNotepad(notepadDriver);
        notepad.save(summary, summaryPath);
        scenario.log("Saved timestamped calculation summary: " + summaryPath);
    }

    @Then("user reopens the summary and verifies all contents")
    public void verifySummary() {
        notepad.reopenAndVerify(summaryPath, summary);
        scenario.log("Reopened summary in Notepad and verified UI and file contents");
    }

    @After("@desktop_Automation_TestCase")
    public void tearDown() {
        try {
            if (scenario != null && scenario.isFailed()) {
                WindowsDriver active = notepadDriver != null ? notepadDriver : calculatorDriver;
                if (active != null) {
                    scenario.attach(active.getScreenshotAs(OutputType.BYTES), "image/png", "desktop failure");
                }
            }
        } finally {
            try {
                if (notepadDriver != null) {
                    notepadDriver.quit();
                }
            } finally {
                if (calculatorDriver != null) {
                    calculatorDriver.quit();
                }
            }
        }
    }

    private URL serverUrl() {
        try {
            return new URL(System.getProperty("desktop.serverUrl", "http://127.0.0.1:4723"));
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Invalid Windows automation server URL", e);
        }
    }
}
