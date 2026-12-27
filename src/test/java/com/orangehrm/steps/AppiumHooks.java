package com.orangehrm.steps;

import com.orangehrm.mobile.AppiumServiceManager;
import io.cucumber.java.AfterAll;

public class AppiumHooks {
    @AfterAll
    public static void stopFrameworkOwnedAppium() {
        AppiumServiceManager.currentRun().stopOwned();
    }
}
