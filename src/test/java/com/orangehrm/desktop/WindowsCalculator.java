package com.orangehrm.desktop;

import com.orangehrm.utils.AppiumLocatorRepository;
import io.appium.java_client.windows.WindowsDriver;
import java.time.Duration;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public final class WindowsCalculator {
    private final WindowsDriver driver;
    private final AppiumLocatorRepository locators;
    private final WebDriverWait wait;

    public WindowsCalculator(WindowsDriver driver) {
        this.driver = driver;
        this.locators = new AppiumLocatorRepository("/locators/windows-calculator.json", null);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(15));
    }

    public String calculate(String left, String operator, String right) {
        click("clearButton");
        digits(left);
        click(switch (operator) {
            case "+" -> "plusButton";
            case "-" -> "minusButton";
            case "*" -> "multiplyButton";
            case "/" -> "divideButton";
            default -> throw new IllegalArgumentException("Unsupported calculation operator: " + operator);
        });
        digits(right);
        click("equalButton");
        String text = wait.until(ExpectedConditions.visibilityOfElementLocated(
                locators.get("result"))).getText();
        return text.replaceFirst("^.*?(-?\\d[\\d,.]*)\\s*$", "$1").replace(",", "");
    }

    private void digits(String value) {
        if (!value.matches("\\d+")) {
            throw new IllegalArgumentException("Calculator input must contain non-negative integer digits: " + value);
        }
        for (char digit : value.toCharArray()) {
            click("digitButton", digit);
        }
    }

    private void click(String name, Object... arguments) {
        wait.until(ExpectedConditions.elementToBeClickable(locators.get(name, arguments))).click();
    }
}
