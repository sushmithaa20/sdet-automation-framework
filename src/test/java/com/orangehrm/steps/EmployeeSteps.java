package com.orangehrm.steps;

import com.microsoft.playwright.Page;
import com.orangehrm.screens.EmployeeScreen;
import com.orangehrm.screens.LoginScreen;
import com.orangehrm.utils.BrowserFactory;
import com.orangehrm.utils.Employee;
import com.orangehrm.utils.EmployeeInput;
import com.orangehrm.utils.LocatorRepository;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EmployeeSteps {
    private BrowserFactory browser;
    private Page page;
    private LoginScreen login;
    private EmployeeScreen employees;
    private Scenario scenario;
    private final List<Employee> created = new ArrayList<>();
    private final Map<String, Employee> employeesByAlias = new HashMap<>();
    private final Map<String, Employee> originalEmployeesByAlias = new HashMap<>();

    @Before("@web_Automation_TestCase")
    public void setUp(Scenario scenario) {
        this.scenario = scenario;
        browser = new BrowserFactory();
        page = browser.page();
        LocatorRepository locators = new LocatorRepository();
        login = new LoginScreen(page, locators, scenario::log);
        employees = new EmployeeScreen(page, locators, scenario::log);
    }

    @Given("user logs in to {string}")
    public void login(String application) {
        if (!"OrangeHRM".equalsIgnoreCase(application)) {
            throw new IllegalArgumentException("Unsupported application: " + application);
        }
        login.login(System.getProperty("baseUrl", "https://opensource-demo.orangehrmlive.com"),
                System.getenv().getOrDefault("ORANGEHRM_USERNAME", "Admin"),
                System.getenv().getOrDefault("ORANGEHRM_PASSWORD", "admin123"));
    }

    @When("user creates employee {string} with:")
    public void createEmployee(String alias, DataTable employeeData) {
        if (employeesByAlias.containsKey(alias)) {
            throw new IllegalArgumentException("Employee alias is already in use: " + alias);
        }
        Map<String, String> requested = employeeData.asMap(String.class, String.class);
        EmployeeInput input = EmployeeInput.from(requested);
        scenario.log("Requested data for " + alias + ": employeeId=" + requested.get("employeeId")
                + ", firstName=" + requested.get("firstName") + ", lastName=" + requested.get("lastName"));
        Employee employee = employees.create(input);
        employeesByAlias.put(alias, employee);
        originalEmployeesByAlias.put(alias, employee);
        created.add(employee);
    }

    @Then("user verifies employee {string} can be found with {string} details")
    public void verifyEmployeeDetails(String alias, String details) {
        Employee employee = expectedEmployee(alias, details);
        employees.search(employee.id());
        employees.assertEmployee(employee);
    }

    @When("user updates employee {string} with {string} as {string}")
    public void updateEmployeeField(String alias, String field, String value) {
        requireLastNameField(field);
        Employee employee = employee(alias);
        employees.updateLastName(employee, value);
        employeesByAlias.put(alias, employee.withLastName(value));
    }

    @Then("user verifies employee {string} has {string} as {string}")
    public void verifyEmployeeField(String alias, String field, String value) {
        requireLastNameField(field);
        Employee employee = employee(alias);
        if (!employee.lastName().equals(value)) {
            throw new AssertionError("Expected employee " + alias + " to have last name " + value);
        }
        employees.search(employee.id());
        employees.assertEmployee(employee);
    }

    @When("user deletes employee {string}")
    public void deleteEmployee(String alias) {
        Employee employee = employee(alias);
        employees.delete(employee);
        created.removeIf(createdEmployee -> createdEmployee.id().equals(employee.id()));
    }

    @Then("user verifies employee {string} is {string} in the system")
    public void verifyEmployeePresence(String alias, String expectedPresence) {
        Employee employee = employee(alias);
        switch (expectedPresence.toLowerCase(Locale.ROOT)) {
            case "present" -> {
                employees.search(employee.id());
                employees.assertEmployee(employee);
            }
            case "no longer found" -> employees.assertAbsent(employee.id());
            default -> throw new IllegalArgumentException("Unsupported employee presence: " + expectedPresence);
        }
    }

    private Employee expectedEmployee(String alias, String details) {
        return switch (details.toLowerCase(Locale.ROOT)) {
            case "original" -> originalEmployeesByAlias.getOrDefault(alias, employee(alias));
            case "current" -> employee(alias);
            default -> throw new IllegalArgumentException("Unsupported employee details: " + details);
        };
    }

    private void requireLastNameField(String field) {
        if (!"last name".equalsIgnoreCase(field)) {
            throw new IllegalArgumentException("Only the last name field is supported: " + field);
        }
    }

    private Employee employee(String alias) {
        Employee employee = employeesByAlias.get(alias);
        if (employee == null) {
            throw new IllegalArgumentException("No employee has been created with alias: " + alias);
        }
        return employee;
    }

    @After("@web_Automation_TestCase")
    public void tearDown(Scenario scenario) {
        if (browser == null) {
            return;
        }
        Throwable failure = null;
        try {
            if (scenario.isFailed() && page != null) {
                try {
                    scenario.attach(page.screenshot(), "image/png", "failure");
                } catch (RuntimeException e) {
                    failure = e;
                }
            }
            if (Boolean.parseBoolean(System.getProperty("cleanup", "true"))) {
                for (Employee employee : created) {
                    try {
                        employees.cleanup(employee);
                    } catch (RuntimeException | AssertionError e) {
                        if (failure == null) {
                            failure = e;
                        } else {
                            failure.addSuppressed(e);
                        }
                    }
                }
            }
        } finally {
            browser.close();
        }
        if (failure != null) {
            throw new AssertionError("Screenshot or test-data cleanup failed", failure);
        }
    }
}
