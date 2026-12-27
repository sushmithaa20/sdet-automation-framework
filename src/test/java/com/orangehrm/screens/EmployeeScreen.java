package com.orangehrm.screens;

import com.microsoft.playwright.ElementHandle;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.orangehrm.keywords.WebKeywords;
import com.orangehrm.utils.Employee;
import com.orangehrm.utils.EmployeeInput;
import com.orangehrm.utils.LocatorRepository;
import java.util.regex.Pattern;
import java.util.function.Consumer;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.Assert.assertEquals;

public final class EmployeeScreen {
    private final Page page;
    private final LocatorRepository locators;
    private final WebKeywords web;
    private final Consumer<String> log;

    public EmployeeScreen(Page page, LocatorRepository locators, Consumer<String> log) {
        this.page = page;
        this.locators = locators;
        this.web = new WebKeywords(page, locators, log);
        this.log = log;
    }

    public Employee create(EmployeeInput input) {
        web.click("pimLink");
        web.click("addEmployeeLink");
        String employeeId;
        if (input.idSource() == Employee.IdSource.APPLICATION_DEFAULT) {
            Locator idField = web.element("employeeId");
            assertThat(idField).hasValue(Pattern.compile(".*\\S.*"),
                    new LocatorAssertions.HasValueOptions().setTimeout(20_000));
            employeeId = idField.inputValue().trim();
            if (employeeId.isEmpty()) {
                throw new IllegalStateException("OrangeHRM did not provide a default employee ID");
            }
            log.accept("Employee ID supplied by OrangeHRM: " + employeeId);
        } else {
            employeeId = input.employeeId().orElseThrow();
            web.fill("employeeId", employeeId);
        }
        web.fill("firstName", input.firstName());
        web.fill("lastName", input.lastName());
        assertInput("employeeId", "Employee ID", employeeId);
        assertInput("firstName", "First name", input.firstName());
        assertInput("lastName", "Last name", input.lastName());
        web.click("saveButton");
        log.accept("Waiting for the employee details page after saving");
        try {
            page.waitForURL("**/pim/viewPersonalDetails/empNumber/**");
        } catch (TimeoutError failure) {
            log.accept("Timed out waiting for the employee details page; current URL: " + page.url());
            throw failure;
        }
        log.accept("Employee created; ID source: " + input.idSource());
        return new Employee(employeeId, input.firstName(), input.lastName(), input.idSource());
    }

    public void search(String id) {
        search(id, false);
    }

    private void search(String id, boolean verifyNoRecordsToast) {
        log.accept("Searching for employee ID: " + id);
        web.click("pimLink");
        web.click("employeeListLink");
        Locator summary = web.element("resultSummary");
        summary.waitFor();
        ElementHandle previousSummary = summary.elementHandle();
        web.fill("employeeId", id);
        Locator toast = web.element("infoToastMessage");
        if (verifyNoRecordsToast) {
            assertThat(toast).hasCount(0);
            log.accept("No-records toast expected: No Records Found");
        }
        web.click("searchButton");
        if (verifyNoRecordsToast) {
            assertThat(toast).isVisible(new LocatorAssertions.IsVisibleOptions().setTimeout(20_000));
            String actual = toast.innerText().trim();
            logComparison("No-records toast", "No Records Found", actual);
            assertEquals("No-records toast message", "No Records Found", actual);
        }
        page.waitForFunction("(previous) => !previous.isConnected", previousSummary);
        summary.waitFor();
        web.element("loadingSpinner").waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN));
        log.accept("Search results finished loading");
    }

    private Locator row(String id) {
        Locator exactId = page.locator(locators.get("employeeCellRole"))
                .getByText(id, new Locator.GetByTextOptions().setExact(true));
        return page.locator(locators.get("employeeRows")).filter(new Locator.FilterOptions().setHas(exactId));
    }

    public void assertEmployee(Employee employee) {
        Locator result = row(employee.id());
        assertThat(result).hasCount(1);
        Locator cells = result.locator(locators.get("employeeCellRole"));
        assertCell(cells.nth(1), "Employee ID", employee.id());
        assertCell(cells.nth(2), "First name", employee.firstName());
        assertCell(cells.nth(3), "Last name", employee.lastName());
        log.accept("Verified employee ID, first name and last name");
    }

    private void assertCell(Locator cell, String label, String expected) {
        log.accept(label + " expected: " + expected);
        try {
            assertThat(cell).hasText(expected);
        } catch (AssertionError failure) {
            log.accept(label + " comparison FAILED: " + failure.getMessage());
            throw failure;
        }
        String actual = cell.innerText().trim();
        logComparison(label, expected, actual);
        assertEquals(label + " from search results", expected, actual);
    }

    private void assertInput(String name, String label, String expected) {
        log.accept(label + " expected in form: " + expected);
        Locator field = web.element(name);
        try {
            assertThat(field).hasValue(expected);
        } catch (AssertionError failure) {
            log.accept(label + " form comparison FAILED: " + failure.getMessage());
            throw failure;
        }
        String actual = field.inputValue();
        logComparison(label + " in form", expected, actual);
        assertEquals(label + " from form", expected, actual);
    }

    private void logComparison(String label, String expected, String actual) {
        log.accept(label + " | expected: " + expected + " | actual: " + actual
                + " | " + (expected.equals(actual) ? "MATCH" : "MISMATCH"));
    }

    public void updateLastName(Employee employee, String newLastName) {
        search(employee.id());
        assertEmployee(employee);
        row(employee.id()).locator(locators.get("editButton")).click();
        assertThat(web.element("firstName")).hasValue(employee.firstName());
        web.fill("lastName", newLastName);
        assertInput("lastName", "Updated last name", newLastName);
        web.click("saveButton");
        assertThat(page.locator(locators.get("updateConfirmation"))).isVisible();
        log.accept("Employee update confirmation displayed");
    }

    public void delete(Employee employee) {
        search(employee.id());
        deleteSearchResult(employee);
    }

    public void cleanup(Employee employee) {
        search(employee.id());
        if (row(employee.id()).count() == 0) {
            assertThat(web.element("resultSummary")).hasText(Pattern.compile("No Records Found"));
            return;
        }
        deleteSearchResult(employee);
    }

    private void deleteSearchResult(Employee employee) {
        Locator result = row(employee.id());
        assertThat(result).hasCount(1);
        assertThat(result.locator(locators.get("employeeCellRole")).nth(2)).hasText(employee.firstName());
        result.locator(locators.get("deleteButton")).click();
        web.click("confirmDelete");
        assertThat(page.locator(locators.get("deleteConfirmation"))).isVisible();
        log.accept("Employee deletion confirmation displayed");
    }

    public void assertAbsent(String id) {
        search(id, true);
        log.accept("Expected employee ID " + id + " to be absent");
        assertThat(web.element("resultSummary")).hasText(Pattern.compile("No Records Found"));
        int actualCount = row(id).count();
        log.accept("Employee ID " + id + " | expected matching rows: 0 | actual: " + actualCount
                + " | " + (actualCount == 0 ? "MATCH" : "MISMATCH"));
        assertEquals("Deleted employee should not appear", 0, actualCount);
        log.accept("Verified employee is absent from search results");
    }
}
