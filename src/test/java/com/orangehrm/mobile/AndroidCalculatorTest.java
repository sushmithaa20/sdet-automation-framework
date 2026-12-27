package com.orangehrm.mobile;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class AndroidCalculatorTest {
    @Test
    public void clearsHistoryUsingDedicatedHistoryButtonAndConfirmation() {
        CalculatorUi ui = new CalculatorUi(true, true, true);
        new AndroidCalculator(ui.driver(), "com.google.android.calculator", Duration.ofSeconds(2)).clearHistory();
        assertEquals(List.of("history-toggle", "more", "clear-menu", "confirm"), ui.clicks);
    }

    @Test
    public void supportsOlderHistoryMenuAndImmediateClear() {
        CalculatorUi ui = new CalculatorUi(false, false, true);
        new AndroidCalculator(ui.driver(), "com.google.android.calculator", Duration.ofSeconds(2)).clearHistory();
        assertEquals(List.of("more", "history-menu", "more", "clear-menu"), ui.clicks);
    }

    @Test
    public void clearsHistoryWhenHistoryScreenIsAlreadyOpen() {
        CalculatorUi ui = new CalculatorUi(true, true, true);
        ui.state = "history";
        new AndroidCalculator(ui.driver(), "com.google.android.calculator", Duration.ofSeconds(2)).clearHistory();
        assertEquals(List.of("more", "clear-menu", "confirm"), ui.clicks);
    }

    @Test
    public void failsIfHistoryRemainsAfterClear() {
        CalculatorUi ui = new CalculatorUi(true, false, false);
        AndroidCalculator calculator = new AndroidCalculator(ui.driver(), "com.google.android.calculator",
                Duration.ofMillis(200));
        assertThrows(TimeoutException.class, calculator::clearHistory);
    }

    @Test
    public void handlesDismissPopupAndReopensHistoryToVerifyDeletion() {
        CalculatorUi ui = new CalculatorUi(true, true, true);
        ui.dismissPopup = true;
        ui.returnToCalculator = true;
        new AndroidCalculator(ui.driver(), "com.google.android.calculator", Duration.ofSeconds(2)).clearHistory();
        assertEquals(List.of("history-toggle", "more", "clear-menu", "confirm", "history-toggle"), ui.clicks);
    }

    @Test
    public void failsIfDismissPopupClosesButHistoryWasNotDeleted() {
        CalculatorUi ui = new CalculatorUi(true, true, false);
        ui.dismissPopup = true;
        ui.returnToCalculator = true;
        AndroidCalculator calculator = new AndroidCalculator(ui.driver(), "com.google.android.calculator",
                Duration.ofMillis(200));
        assertThrows(TimeoutException.class, calculator::clearHistory);
        assertEquals(List.of("history-toggle", "more", "clear-menu", "confirm", "history-toggle"), ui.clicks);
    }

    @Test
    public void opensClockButtonEvenWhenHistoryContainerIsVisibleOnCalculatorScreen() {
        CalculatorUi ui = new CalculatorUi(true, true, true);
        ui.containerOnCalculator = true;
        ui.dismissPopup = true;
        ui.returnToCalculator = true;
        new AndroidCalculator(ui.driver(), "com.google.android.calculator", Duration.ofSeconds(2)).clearHistory();
        assertEquals(List.of("history-toggle", "more", "clear-menu", "confirm", "history-toggle"), ui.clicks);
    }

    private static final class CalculatorUi {
        private final boolean directHistory;
        private final boolean confirmation;
        private final boolean clears;
        private final List<String> clicks = new ArrayList<>();
        private String state = "main";
        private boolean dismissPopup;
        private boolean returnToCalculator;
        private boolean containerOnCalculator;

        private CalculatorUi(boolean directHistory, boolean confirmation, boolean clears) {
            this.directHistory = directHistory;
            this.confirmation = confirmation;
            this.clears = clears;
        }

        private WebDriver driver() {
            return (WebDriver) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{WebDriver.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "findElements" -> elements((By) args[0]);
                        case "findElement" -> {
                            List<WebElement> matches = elements((By) args[0]);
                            if (matches.isEmpty()) {
                                throw new NoSuchElementException(args[0].toString());
                            }
                            yield matches.get(0);
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private List<WebElement> elements(By locator) {
            String selector = locator.toString();
            if (selector.endsWith(":id/history_toggle_button_filled") && state.equals("history") && directHistory) {
                return List.of(element("history-open"));
            }
            if (selector.endsWith(":id/history_toggle_button")
                    && (state.equals("main") || state.equals("empty-main")) && directHistory) {
                return List.of(element("history-toggle"));
            }
            if (selector.contains("More options") && (state.equals("main") || state.equals("history"))) {
                return List.of(element("more"));
            }
            if (selector.contains("@text='History'") && state.equals("main-menu")) {
                return List.of(element("history-menu"));
            }
            if (selector.contains(":id/history_formula")
                    && (state.equals("history") || state.equals("history-menu") || state.equals("dialog"))) {
                return List.of(element("formula"));
            }
            if (selector.contains(":id/history_recycler_view") && (state.equals("history") || state.equals("empty")
                    || containerOnCalculator && (state.equals("main") || state.equals("empty-main")))) {
                return List.of(element("history-list"));
            }
            if (selector.contains("@text='Clear history'") && state.equals("history-menu")) {
                return List.of(element("clear-menu"));
            }
            if (selector.contains("@text='CLEAR'") && state.equals("dialog")) {
                return List.of(element("confirm"));
            }
            if (state.equals("dialog") && (dismissPopup
                    ? selector.contains("@text='Dismiss'") : selector.contains("@text='CANCEL'"))) {
                return List.of(element("cancel"));
            }
            return List.of();
        }

        private WebElement element(String name) {
            return (WebElement) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{WebElement.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "isDisplayed", "isEnabled" -> true;
                        case "click" -> {
                            clicks.add(name);
                            state = switch (name) {
                                case "history-toggle", "history-menu" -> state.equals("empty-main") ? "empty" : "history";
                                case "more" -> state.equals("main") ? "main-menu" : "history-menu";
                                case "clear-menu" -> confirmation ? "dialog" : clears ? "empty" : "history";
                                case "confirm" -> returnToCalculator
                                        ? clears ? "empty-main" : "main"
                                        : clears ? "empty" : "history";
                                default -> throw new IllegalStateException("Unexpected click: " + name);
                            };
                            yield null;
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }
    }
}
