package com.orangehrm.mobile;

import com.orangehrm.utils.AppiumLocatorRepository;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public final class AndroidCalculator {
    private final WebDriver driver;
    private final AppiumLocatorRepository locators;
    private final WebDriverWait wait;

    public AndroidCalculator(WebDriver driver, String appPackage) {
        this(driver, appPackage, Duration.ofSeconds(15));
    }

    AndroidCalculator(WebDriver driver, String appPackage, Duration timeout) {
        this.driver = driver;
        this.locators = new AppiumLocatorRepository("/locators/android-calculator.json", appPackage);
        this.wait = new WebDriverWait(driver, timeout);
    }

    public String calculate(String left, String operator, String right) {
        click("clearButton");
        digits(left);
        click(switch (operator) {
            case "+" -> "additionButton";
            case "-" -> "subtractionButton";
            case "*" -> "multiplicationButton";
            case "/" -> "divisionButton";
            default -> throw new IllegalArgumentException("Unsupported calculation operator: " + operator);
        });
        digits(right);
        click("equalsButton");
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator("result")))
                .getText().replace(",", "").trim();
    }

    public void clearHistory() {
        openHistory();
        wait.until(ExpectedConditions.visibilityOfElementLocated(locator("historyFormula")));
        wait.until(ExpectedConditions.elementToBeClickable(locator("moreOptions"))).click();
        wait.until(ExpectedConditions.elementToBeClickable(locator("clearHistoryMenu"))).click();

        By confirm = locator("confirmClearHistory");
        By cancel = locator("cancelClearHistory");
        ClearResult result = wait.withMessage("Waiting for the Clear history confirmation or empty history")
                .until(d -> {
            if (clickable(d, confirm) != null && clickable(d, cancel) != null) {
                return ClearResult.CONFIRMATION;
            }
            return historyEmpty(d) ? ClearResult.CLEARED : null;
        });
        if (result == ClearResult.CONFIRMATION) {
            wait.until(ExpectedConditions.elementToBeClickable(confirm)).click();
            wait.withMessage("Waiting for the Clear history popup to close")
                    .until(d -> clickable(d, confirm) == null && clickable(d, cancel) == null);
            openHistory();
        }
        wait.withMessage("Verifying that the visible history list contains no calculation entries")
                .until(this::historyEmpty);
    }

    private void openHistory() {
        WebElement historyButton = clickable(driver, locator("historyToggleButton"));
        if (historyButton != null) {
            historyButton.click();
            wait.withMessage("Waiting for the clock button to open History")
                    .until(d -> clickable(d, locator("historyToggleButton")) == null);
            return;
        }
        if (driver.findElements(locator("historyToggleButtonFilled")).stream().anyMatch(WebElement::isDisplayed)
                || driver.findElements(locator("historyRecyclerView")).stream().anyMatch(WebElement::isDisplayed)) {
            return;
        }
        wait.until(ExpectedConditions.elementToBeClickable(locator("moreOptions"))).click();
        wait.until(ExpectedConditions.elementToBeClickable(locator("historyMenu"))).click();
    }

    private boolean historyEmpty(WebDriver driver) {
        return clickable(driver, locator("historyToggleButton")) == null
                && driver.findElements(locator("historyRecyclerView")).stream().anyMatch(WebElement::isDisplayed)
                && driver.findElements(locator("historyFormula")).isEmpty();
    }

    private WebElement clickable(WebDriver driver, By locator) {
        return driver.findElements(locator).stream()
                .filter(element -> element.isDisplayed() && element.isEnabled())
                .findFirst().orElse(null);
    }

    private enum ClearResult { CONFIRMATION, CLEARED }

    private void digits(String value) {
        if (!value.matches("\\d+")) {
            throw new IllegalArgumentException("Calculator input must contain non-negative integer digits: " + value);
        }
        for (char digit : value.toCharArray()) {
            wait.until(ExpectedConditions.elementToBeClickable(locator("digitButton", digit))).click();
        }
    }

    private By locator(String name, Object... arguments) {
        return locators.get(name, arguments);
    }

    private void click(String name) {
        wait.until(ExpectedConditions.elementToBeClickable(locator(name))).click();
    }
}
