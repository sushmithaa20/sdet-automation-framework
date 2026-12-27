package com.orangehrm.steps;

import com.orangehrm.mobile.AndroidCalculator;
import com.orangehrm.mobile.AppiumServiceManager;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Map;
import org.openqa.selenium.OutputType;
import static org.junit.Assert.assertEquals;

public class MobileSteps {
    private AndroidDriver driver;
    private AndroidCalculator calculator;
    private Scenario scenario;

    @Before("@mobile_Automation_TestCase")
    public void setUp(Scenario scenario) {
        this.scenario = scenario;
        scenario.log(AppiumServiceManager.currentRun().ensureRunning(
                System.getProperty("mobile.serverUrl", "http://127.0.0.1:4723")));
    }

    @Given("user launches the {string}")
    public void launch(String application) {
        if (!"Android Calculator".equalsIgnoreCase(application.trim())) {
            throw new IllegalArgumentException("Unsupported mobile application: " + application);
        }
        String appPackage = System.getProperty("mobile.appPackage", "com.google.android.calculator");
        UiAutomator2Options options = new UiAutomator2Options()
                .setDeviceName(System.getProperty("mobile.deviceName", "Android Emulator"))
                .setNoReset(true)
                .setAppPackage(appPackage)
                .setAppActivity(System.getProperty("mobile.appActivity",
                        "com.android.calculator2.Calculator"));
        String udid = System.getProperty("mobile.udid");
        if (udid != null && !udid.isBlank()) {
            options.setUdid(udid);
        }
        String app = System.getProperty("mobile.app");
        if (app != null && !app.isBlank()) {
            options.setApp(app);
        }
        try {
            driver = new AndroidDriver(new URL(System.getProperty("mobile.serverUrl", "http://127.0.0.1:4723")),
                    options);
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Invalid Appium server URL", e);
        }
        calculator = new AndroidCalculator(driver, appPackage);
        scenario.log("Launched Android Calculator using UiAutomator2");
    }

    @When("user performs mobile calculations:")
    public void calculate(DataTable table) {
        for (Map<String, String> row : table.asMaps()) {
            String actual = calculator.calculate(row.get("left"), row.get("operator"), row.get("right"));
            assertEquals("Mobile Calculator result", row.get("expected"), actual);
            scenario.log("Validated calculation: " + row.get("left") + " " + row.get("operator") + " "
                    + row.get("right") + " = " + actual);
        }
    }

    @Then("user clears the mobile calculation history")
    public void clearHistory() {
        calculator.clearHistory();
        scenario.log("Cleared Calculator history and verified entries are absent");
    }

    @After("@mobile_Automation_TestCase")
    public void tearDown() {
        if (driver != null) {
            try {
                if (scenario.isFailed()) {
                    scenario.attach(driver.getScreenshotAs(OutputType.BYTES), "image/png", "mobile failure");
                }
            } finally {
                driver.quit();
            }
        }
    }
}
