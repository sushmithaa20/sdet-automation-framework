package com.orangehrm.runner;

import io.cucumber.junit.Cucumber;
import io.cucumber.junit.CucumberOptions;
import org.junit.runner.RunWith;

@RunWith(Cucumber.class)
@CucumberOptions(
        features = "src/test/resources/features",
        glue = "com.orangehrm.steps",
        tags = "not @desktop_Automation_TestCase and not @mobile_Automation_TestCase",
        plugin = {"pretty", "html:target/cucumber-report.html", "json:target/cucumber-report.json",
                "com.orangehrm.reporting.RobotReportPlugin", "com.orangehrm.reporting.ReportArchivePlugin"}
)
public class EmployeeTest {
}
