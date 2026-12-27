package com.orangehrm.utils;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public record EmployeeInput(Optional<String> employeeId, String firstName, String lastName,
                            Employee.IdSource idSource) {
    private static final Set<String> REQUIRED_FIELDS = Set.of("employeeId", "firstName", "lastName");

    public EmployeeInput {
        if (employeeId == null || firstName == null || firstName.isBlank()
                || lastName == null || lastName.isBlank() || idSource == null) {
            throw new IllegalArgumentException("Employee data must include a valid ID mode and non-blank names");
        }
        boolean hasId = employeeId.isPresent();
        if (hasId == (idSource == Employee.IdSource.APPLICATION_DEFAULT)) {
            throw new IllegalArgumentException("Employee ID value does not match its ID source");
        }
    }

    public static EmployeeInput from(Map<String, String> fields) {
        if (!fields.keySet().equals(REQUIRED_FIELDS)) {
            throw new IllegalArgumentException("Employee data must contain exactly: " + REQUIRED_FIELDS);
        }

        String idValue = requiredValue(fields, "employeeId");
        String firstNameValue = requiredValue(fields, "firstName");
        String lastNameValue = requiredValue(fields, "lastName");
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 9);

        Optional<String> employeeId;
        Employee.IdSource idSource;
        if (idValue.equalsIgnoreCase("default")) {
            employeeId = Optional.empty();
            idSource = Employee.IdSource.APPLICATION_DEFAULT;
        } else if (idValue.equalsIgnoreCase("unique")) {
            employeeId = Optional.of("Q" + token);
            idSource = Employee.IdSource.TEST_GENERATED;
        } else {
            employeeId = Optional.of(idValue);
            idSource = Employee.IdSource.EXPLICIT;
        }

        return new EmployeeInput(
                employeeId,
                resolveName(firstNameValue, "Auto", token),
                resolveName(lastNameValue, "Tester", token),
                idSource);
    }

    private static String requiredValue(Map<String, String> fields, String name) {
        String value = fields.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Employee field must not be blank: " + name);
        }
        return value.trim();
    }

    private static String resolveName(String value, String prefix, String token) {
        return value.equalsIgnoreCase("unique") ? prefix + token : value;
    }
}
