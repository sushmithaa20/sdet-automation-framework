package com.orangehrm.screens;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.orangehrm.utils.Employee;
import com.orangehrm.utils.EmployeeInput;
import com.orangehrm.utils.LocatorRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class EmployeeScreenTest {
    @Test
    public void waitsForApplicationGeneratedEmployeeId() {
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            prepareEmployeeForm(page, true);
            EmployeeInput input = EmployeeInput.from(Map.of(
                    "employeeId", "default", "firstName", "Avery", "lastName", "Stone"));

            Employee employee = new EmployeeScreen(page, new LocatorRepository(), ignored -> {}).create(input);

            assertEquals("7123", employee.id());
            assertEquals(Employee.IdSource.APPLICATION_DEFAULT, employee.idSource());
        }
    }

    @Test
    public void logsCurrentUrlWhenEmployeeSaveDoesNotNavigate() {
        List<String> messages = new ArrayList<>();
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            page.setDefaultTimeout(750);
            prepareEmployeeForm(page, false);
            EmployeeInput input = EmployeeInput.from(Map.of(
                    "employeeId", "default", "firstName", "Avery", "lastName", "Stone"));
            EmployeeScreen screen = new EmployeeScreen(page, new LocatorRepository(), messages::add);

            assertThrows(TimeoutError.class, () -> screen.create(input));
            assertTrue(messages.stream().anyMatch(message ->
                    message.contains("Timed out waiting for the employee details page")
                            && message.contains("http://employee.test/")));
        }
    }

    private static void prepareEmployeeForm(Page page, boolean redirectAfterSave) {
        String saveAction = redirectAfterSave
                ? "history.pushState({}, '', '/pim/viewPersonalDetails/empNumber/1')"
                : "";
        page.route("**/*", route -> route.fulfill(new Route.FulfillOptions()
                .setContentType("text/html").setBody("""
                        <a href="/pim/viewPimModule" onclick="return false">PIM</a>
                        <a href="#" onclick="setTimeout(() => document.getElementById('eid').value = '7123', 300); return false">Add Employee</a>
                        <form>
                          <div class="oxd-input-group"><label>Employee Id</label><input id="eid"></div>
                          <input name="firstName"><input name="lastName">
                          <button onclick="event.preventDefault(); %s">Save</button>
                        </form>
                        """.formatted(saveAction))));
        page.navigate("http://employee.test/");
    }

    @Test
    public void logsExpectedAndActualValuesAndRejectsMismatches() {
        List<String> messages = new ArrayList<>();
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            page.setContent("<div class='oxd-table-body'><div class='oxd-table-card'>"
                    + "<div role='cell'></div><div role='cell'>1234</div>"
                    + "<div role='cell'>Avery</div><div role='cell'>Stone</div></div></div>");
            EmployeeScreen screen = new EmployeeScreen(page, new LocatorRepository(), messages::add);
            screen.assertEmployee(new Employee("1234", "Avery", "Stone", Employee.IdSource.EXPLICIT));
            assertTrue(messages.contains("First name | expected: Avery | actual: Avery | MATCH"));

            PlaywrightAssertions.setDefaultAssertionTimeout(500);
            try {
                assertThrows(AssertionError.class, () -> screen.assertEmployee(
                        new Employee("1234", "Avery", "Wrong", Employee.IdSource.EXPLICIT)));
                assertTrue(messages.stream().anyMatch(message ->
                        message.contains("Last name comparison FAILED")
                                && message.contains("Wrong") && message.contains("Stone")));
            } finally {
                PlaywrightAssertions.setDefaultAssertionTimeout(5000);
            }
        }
    }

    @Test
    public void verifiesAndLogsTransientNoRecordsToastBeforeResultsFinishLoading() {
        List<String> messages = new ArrayList<>();
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            prepareSearchPage(page, "No Records Found", false);
            new EmployeeScreen(page, new LocatorRepository(), messages::add).assertAbsent("9999999999");

            assertTrue(messages.contains("No-records toast | expected: No Records Found | actual: No Records Found | MATCH"));
            assertTrue(messages.stream().anyMatch(message -> message.contains("expected matching rows: 0 | actual: 0 | MATCH")));
        }
    }

    @Test
    public void rejectsWrongToastEvenWhenAnOldMatchingToastWasVisible() {
        List<String> messages = new ArrayList<>();
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            prepareSearchPage(page, "Unexpected message", true);
            EmployeeScreen screen = new EmployeeScreen(page, new LocatorRepository(), messages::add);

            assertThrows(AssertionError.class, () -> screen.assertAbsent("9999999999"));
            assertTrue(messages.contains("No-records toast | expected: No Records Found | actual: Unexpected message | MISMATCH"));
        }
    }

    private static void prepareSearchPage(Page page, String toastMessage, boolean staleToast) {
        page.setContent("""
                <a href="/pim/viewPimModule" onclick="return false">PIM</a>
                <a href="#" onclick="return false">Employee List</a>
                <div class="oxd-input-group"><label>Employee Id</label><input></div>
                <span id="summary">(1) Record Found</span>
                <div class="oxd-table-body"></div>
                <button onclick="search()">Search</button>
                <script>
                  if (%s) {
                    document.body.insertAdjacentHTML('beforeend', '<div id="old" class="oxd-toast--info"><p class="oxd-text--toast-message">No Records Found</p></div>');
                    setTimeout(() => document.getElementById('old').remove(), 500);
                  }
                  function search() {
                    setTimeout(() => {
                      document.body.insertAdjacentHTML('beforeend', '<div id="toast" class="oxd-toast--info"><p class="oxd-text--toast-message">%s</p></div>');
                      setTimeout(() => document.getElementById('toast').remove(), 500);
                    }, 100);
                    setTimeout(() => document.getElementById('summary').outerHTML = '<span>No Records Found</span>', 1000);
                  }
                </script>
                """.formatted(staleToast, toastMessage));
    }
}
