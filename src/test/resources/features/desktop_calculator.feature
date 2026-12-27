@desktop_Automation_TestCase
Feature: Windows Calculator and Notepad

  @desktop_Save_calculator_results_in_Notepad
  Scenario: Save calculator results in Notepad and verify them
    Given user launches Windows Calculator
    When user performs desktop calculations:
      | left | operator | right | expected |
      | 7    | +        | 5     | 12       |
      | 9    | -        | 4     | 5        |
      | 6    | *        | 7     | 42       |
    And user saves the calculation summary in Notepad with timestamp
    Then user reopens the summary and verifies all contents
