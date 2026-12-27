package com.orangehrm.runner;

import com.orangehrm.steps.BookingSteps;
import com.orangehrm.steps.DesktopSteps;
import com.orangehrm.steps.EmployeeSteps;
import com.orangehrm.steps.MobileSteps;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.junit.CucumberOptions;
import io.cucumber.tagexpressions.TagExpressionParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ScenarioTagsTest {
    @Test
    public void defaultRunnerIncludesWebAndApiButExcludesDesktopAndMobile() throws Exception {
        var selection = TagExpressionParser.parse(EmployeeTest.class.getAnnotation(CucumberOptions.class).tags());
        assertTrue(selection.evaluate(featureTags("employee_management.feature")));
        assertTrue(selection.evaluate(featureTags("booking_api.feature")));
        assertFalse(selection.evaluate(featureTags("desktop_calculator.feature")));
        assertFalse(selection.evaluate(featureTags("mobile_calculator.feature")));
    }

    @Test
    public void featureTagsActivateTheirSetupAndCleanup() throws Exception {
        assertHooks("employee_management.feature", EmployeeSteps.class, Scenario.class);
        assertHooks("booking_api.feature", BookingSteps.class);
        assertHooks("desktop_calculator.feature", DesktopSteps.class);
        assertHooks("mobile_calculator.feature", MobileSteps.class);
    }

    @Test
    public void rejectsUnsupportedMobileApplicationBeforeConnecting() {
        assertThrows(IllegalArgumentException.class, () -> new MobileSteps().launch("Other app"));
    }

    private static void assertHooks(String feature, Class<?> steps, Class<?>... tearDownArgs) throws Exception {
        List<String> tags = featureTags(feature);
        String before = steps.getMethod("setUp", Scenario.class).getAnnotation(Before.class).value();
        String after = steps.getMethod(steps == BookingSteps.class ? "cleanUp" : "tearDown", tearDownArgs)
                .getAnnotation(After.class).value();
        assertTrue(feature + " must activate setup", TagExpressionParser.parse(before).evaluate(tags));
        assertTrue(feature + " must activate cleanup", TagExpressionParser.parse(after).evaluate(tags));
    }

    private static List<String> featureTags(String feature) throws Exception {
        try (var input = Objects.requireNonNull(ScenarioTagsTest.class.getResourceAsStream("/features/" + feature));
             var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            return Arrays.asList(reader.readLine().trim().split("\\s+"));
        }
    }
}
