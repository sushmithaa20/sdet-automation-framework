@web_Automation_TestCase
Feature: Employee management

  @web_Create_update_delete_employee
  Scenario: Web - Create, update and delete an employee without affecting another
    Given user logs in to "OrangeHRM"
    When user creates employee "employee1" with:
      | employeeId | default   |
      | firstName  | sushmitha    |
      | lastName   | angadi    |
    And user creates employee "employee2" with:
      | employeeId | default |
      | firstName  | unique |
      | lastName   | unique |
    Then user verifies employee "employee1" can be found with "original" details
    And user verifies employee "employee2" can be found with "original" details
    When user updates employee "employee1" with "last name" as "Patil"
    Then user verifies employee "employee1" has "last name" as "Patil"
    When user deletes employee "employee1"
    Then user verifies employee "employee1" is "no longer found" in the system
    And user verifies employee "employee2" is "present" in the system
    And user verifies employee "employee2" can be found with "original" details

