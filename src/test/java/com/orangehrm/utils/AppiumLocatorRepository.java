package com.orangehrm.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.appium.java_client.AppiumBy;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.openqa.selenium.By;

public final class AppiumLocatorRepository {
    private final String appPackage;
    private final Map<String, LocatorDefinition> locators;

    public AppiumLocatorRepository(String resource, String appPackage) {
        this.appPackage = appPackage;
        try (InputStream input = AppiumLocatorRepository.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("Locator file " + resource + " is missing");
            }
            locators = new ObjectMapper().readValue(input, new TypeReference<>() {});
        } catch (IOException e) {
            throw new IllegalStateException("Could not read locator file " + resource, e);
        }
    }

    public By get(String name, Object... arguments) {
        LocatorDefinition locator = locators.get(name);
        if (locator == null || locator.type() == null || locator.type().isBlank()
                || locator.value() == null || locator.value().isBlank()) {
            throw new IllegalArgumentException("Missing Appium locator: " + name);
        }
        String value = locator.value();
        if (arguments.length > 0) {
            value = value.formatted(arguments);
        }

        return switch (locator.type()) {
            case "id" -> {
                String id = value;
                if (appPackage != null && !appPackage.isBlank()) {
                    id = appPackage + ":id/" + id;
                }
                yield AppiumBy.id(id);
            }
            case "accessibilityId" -> AppiumBy.accessibilityId(value);
            case "className" -> By.className(value);
            case "name" -> By.name(value);
            case "xpath" -> By.xpath(value);
            default -> throw new IllegalStateException("Unsupported Appium locator type: " + locator.type());
        };
    }
}
