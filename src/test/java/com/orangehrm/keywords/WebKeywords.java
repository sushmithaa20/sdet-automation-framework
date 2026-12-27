package com.orangehrm.keywords;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.orangehrm.utils.LocatorRepository;
import java.util.function.Consumer;

public final class WebKeywords {
    private final Page page;
    private final LocatorRepository locators;
    private final Consumer<String> log;

    public WebKeywords(Page page, LocatorRepository locators, Consumer<String> log) {
        this.page = page;
        this.locators = locators;
        this.log = log;
    }

    public Locator element(String name) {
        return page.locator(locators.get(name));
    }

    public void click(String name) {
        log.accept("Clicking " + name);
        element(name).click();
    }

    public void fill(String name, String value) {
        log.accept("Filling " + name);
        element(name).fill(value);
    }
}
