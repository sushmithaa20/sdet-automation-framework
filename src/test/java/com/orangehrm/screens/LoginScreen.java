package com.orangehrm.screens;

import com.microsoft.playwright.Page;
import com.orangehrm.keywords.WebKeywords;
import com.orangehrm.utils.LocatorRepository;
import java.util.function.Consumer;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public final class LoginScreen {
    private final Page page;
    private final WebKeywords web;
    private final Consumer<String> log;

    public LoginScreen(Page page, LocatorRepository locators, Consumer<String> log) {
        this.page = page;
        this.web = new WebKeywords(page, locators, log);
        this.log = log;
    }

    public void login(String baseUrl, String username, String password) {
        log.accept("Opening the OrangeHRM login page");
        page.navigate(baseUrl.replaceAll("/+$", "") + "/web/index.php/auth/login");
        web.fill("username", username);
        web.fill("password", password);
        web.click("loginButton");
        assertThat(web.element("pimLink")).isVisible();
        log.accept("Login verified: PIM navigation is visible");
    }
}
