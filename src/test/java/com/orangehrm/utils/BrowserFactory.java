package com.orangehrm.utils;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

public final class BrowserFactory implements AutoCloseable {
    private final Playwright playwright;
    private final Browser browser;
    private final BrowserContext context;
    private final Page page;

    public BrowserFactory() {
        playwright = Playwright.create();
        var options = new BrowserType.LaunchOptions()
                .setHeadless(!Boolean.parseBoolean(System.getProperty("headed", "false")));
        String channel = System.getProperty("browser.channel", "");
        if (!channel.isBlank()) {
            options.setChannel(channel);
        }
        try {
            browser = playwright.chromium().launch(options);
        } catch (RuntimeException e) {
            playwright.close();
            throw e;
        }
        context = browser.newContext();
        page = context.newPage();
        page.setDefaultTimeout(20_000);
    }

    public Page page() {
        return page;
    }

    @Override
    public void close() {
        try {
            context.close();
        } finally {
            try {
                browser.close();
            } finally {
                playwright.close();
            }
        }
    }

}
