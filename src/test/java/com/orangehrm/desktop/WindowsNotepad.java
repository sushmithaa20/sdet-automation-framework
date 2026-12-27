package com.orangehrm.desktop;

import com.orangehrm.utils.AppiumLocatorRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import static org.junit.Assert.assertEquals;

public final class WindowsNotepad {
    private final WebDriver driver;
    private final AppiumLocatorRepository locators;
    private final WebDriverWait wait;

    public WindowsNotepad(WebDriver driver) {
        this.driver = driver;
        this.locators = new AppiumLocatorRepository("/locators/windows-notepad.json", null);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(15));
    }

    public void save(String text, Path path) {
        try {
            Files.createDirectories(path.getParent());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create desktop results directory", e);
        }
        editor().sendKeys(text);
        editor().sendKeys(Keys.chord(Keys.CONTROL, "s"));
        enterFileName(path);
        wait.until(ignored -> Files.isRegularFile(path));
    }

    public void reopenAndVerify(Path path, String expected) {
        editor().sendKeys(Keys.chord(Keys.CONTROL, "o"));
        enterFileName(path);
        String[] lastActual = {""};
        String actual;
        try {
            actual = wait.until(ignored -> {
                try {
                    WebElement currentEditor = findEditor();
                    if (currentEditor == null) {
                        return null;
                    }
                    lastActual[0] = currentEditor.getText();
                    return normalize(expected).equals(normalize(lastActual[0])) ? lastActual[0] : null;
                } catch (StaleElementReferenceException e) {
                    return null;
                }
            });
        } catch (TimeoutException e) {
            throw new AssertionError("Reopened Notepad content did not match. Expected: "
                    + normalize(expected) + "; last observed: " + normalize(lastActual[0]), e);
        }
        assertEquals("Reopened Notepad content", normalize(expected), normalize(actual));
        try {
            assertEquals("Saved file content", normalize(expected),
                    normalize(Files.readString(path, StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read saved Notepad file: " + path, e);
        }
    }

    private WebElement editor() {
        return wait.until(ignored -> findEditor());
    }

    private WebElement findEditor() {
        for (By locator : new By[]{locators.get("editor"), locators.get("editorNameFallback"),
                locators.get("richEditorFallback")}) {
            for (WebElement element : driver.findElements(locator)) {
                try {
                    if (element.isDisplayed()) {
                        return element;
                    }
                } catch (StaleElementReferenceException e) {
                    // Retry while Notepad replaces its editor.
                }
            }
        }
        return null;
    }

    private void enterFileName(Path path) {
        By fileName = locators.get("fileNameInput");
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(fileName));
        input.clear();
        input.sendKeys(path.toAbsolutePath().toString());
        input.sendKeys(Keys.ENTER);
        wait.until(ExpectedConditions.invisibilityOfElementLocated(fileName));
    }

    private static String normalize(String value) {
        return value.replace("\r\n", "\n").replace("\r", "\n");
    }
}
