package com.orangehrm.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

public final class LocatorRepository {
    private final Map<String, LocatorDefinition> locators;

    public LocatorRepository() {
        try (InputStream input = LocatorRepository.class.getResourceAsStream("/locators/orangehrm.json")) {
            if (input == null) {
                throw new IllegalStateException("Locator file /locators/orangehrm.json is missing");
            }
            locators = new ObjectMapper().readValue(input, new TypeReference<>() {});
        } catch (IOException e) {
            throw new IllegalStateException("Could not read locator file", e);
        }
    }

    public String get(String name) {
        LocatorDefinition locator = locators.get(name);
        if (locator == null || locator.type() == null || locator.type().isBlank()
                || locator.value() == null || locator.value().isBlank()) {
            throw new IllegalArgumentException("Missing locator: " + name);
        }
        return switch (locator.type()) {
            case "css" -> locator.value();
            case "xpath", "role", "text" -> locator.type() + "=" + locator.value();
            default -> throw new IllegalStateException("Unsupported web locator type: " + locator.type());
        };
    }
}
