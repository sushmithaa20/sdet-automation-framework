package com.orangehrm.utils;

public record Employee(String id, String firstName, String lastName, IdSource idSource) {
    public Employee {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Employee ID must not be blank");
        }
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("Employee first name must not be blank");
        }
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Employee last name must not be blank");
        }
        if (idSource == null) {
            throw new IllegalArgumentException("Employee ID source must not be null");
        }
    }

    public Employee withLastName(String name) {
        return new Employee(id, firstName, name, idSource);
    }

    public enum IdSource {
        APPLICATION_DEFAULT,
        TEST_GENERATED,
        EXPLICIT
    }
}
