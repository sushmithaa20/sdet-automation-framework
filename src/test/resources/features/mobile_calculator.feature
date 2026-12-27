@mobile_Automation_TestCase
Feature: Android native Calculator

  @mobile_Validate_calculations_and_clear_history
  Scenario: Mobile - Validate calculations and clear history
    Given user launches the "Android Calculator"
    When user performs mobile calculations:
      | left | operator | right | expected |
      | 7    | +        | 5     | 12       |
      | 9    | -        | 4     | 5        |
      | 6    | *        | 7     | 42       |
    Then user clears the mobile calculation history
