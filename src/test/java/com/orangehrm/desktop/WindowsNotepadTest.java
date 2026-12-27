package com.orangehrm.desktop;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import static org.junit.Assert.assertTrue;

public class WindowsNotepadTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void waitsForReopenedTextInsteadOfReadingStaleEditorContent() throws Exception {
        String expected = "Calculator results\n7 + 5 = 12\n";
        var savedFile = temporaryFolder.newFile().toPath();
        Files.writeString(savedFile, expected, StandardCharsets.UTF_8);
        AtomicBoolean dialogOpen = new AtomicBoolean();
        AtomicInteger editorReads = new AtomicInteger();
        WebElement editor = (WebElement) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{WebElement.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "isDisplayed" -> true;
                    case "sendKeys" -> {
                        dialogOpen.set(true);
                        yield null;
                    }
                    case "getText" -> editorReads.incrementAndGet() == 1 ? "stale content" : expected;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        WebElement input = (WebElement) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{WebElement.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "isDisplayed", "isEnabled" -> true;
                    case "clear" -> null;
                    case "sendKeys" -> {
                        CharSequence[] keys = (CharSequence[]) args[0];
                        if (keys.length == 1 && Keys.ENTER.toString().contentEquals(keys[0])) {
                            dialogOpen.set(false);
                        }
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        WebDriver driver = (WebDriver) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{WebDriver.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findElements" -> List.of(editor);
                    case "findElement" -> {
                        if (!dialogOpen.get()) {
                            throw new NoSuchElementException("File dialog is closed");
                        }
                        yield input;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        new WindowsNotepad(driver).reopenAndVerify(savedFile, expected);

        assertTrue("Editor should be polled until the reopened content appears", editorReads.get() >= 2);
    }
}
