package com.orangehrm.utils;

import java.util.Map;
import java.util.Optional;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class EmployeeInputTest {
    @Test
    public void defaultIdIsLeftForOrangeHrmToProvide() {
        EmployeeInput input = EmployeeInput.from(Map.of(
                "employeeId", "default",
                "firstName", "Sushmitha",
                "lastName", "Angadi"));

        assertEquals(Optional.empty(), input.employeeId());
        assertEquals(Employee.IdSource.APPLICATION_DEFAULT, input.idSource());
        assertEquals("Sushmitha", input.firstName());
        assertEquals("Angadi", input.lastName());
    }

    @Test
    public void uniqueIdAndNamesAreGeneratedByTheTest() {
        EmployeeInput first = EmployeeInput.from(Map.of(
                "employeeId", "unique",
                "firstName", "unique",
                "lastName", "unique"));
        EmployeeInput second = EmployeeInput.from(Map.of(
                "employeeId", "unique",
                "firstName", "unique",
                "lastName", "unique"));

        assertEquals(Employee.IdSource.TEST_GENERATED, first.idSource());
        assertTrue(first.employeeId().orElseThrow().startsWith("Q"));
        assertNotEquals(first.employeeId(), second.employeeId());
        assertNotEquals(first.firstName(), second.firstName());
        assertNotEquals(first.lastName(), second.lastName());
    }

    @Test
    public void explicitValuesAreUsedWithoutReplacement() {
        EmployeeInput input = EmployeeInput.from(Map.of(
                "employeeId", "10002",
                "firstName", "Priya",
                "lastName", "Angadi"));

        assertEquals(Employee.IdSource.EXPLICIT, input.idSource());
        assertEquals(Optional.of("10002"), input.employeeId());
        assertEquals("Priya", input.firstName());
        assertEquals("Angadi", input.lastName());
    }
}
