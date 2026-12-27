@api_Automation_TestCase
Feature: Booking API management

  @api_Create_retrieve_update_delete_bookings
  Scenario: Api - Create, retrieve, update and delete bookings
    Given AI-generated booking data is validated
    And user authenticates with the booking API
    When user creates booking "booking1" from "template 1"
    And user creates booking "booking2" from "template 2"
    Then user verifies the booking "booking1" has its "original" details
    And user verifies the booking "booking2" has its "original" details
    When user updates the "price" of booking "booking1" to "399"
    Then user verifies the booking "booking1" has its "current" details
    When user deletes booking "booking2"
    Then user verifies the booking "booking2" is no longer found
    And user verifies the booking "booking1" has its "current" details

  @api_negative @api_unknown_booking
  Scenario: Api - Reject a request for an unknown booking
    Given AI-generated booking data is validated
    Then an "unknown booking" request is "rejected"

  @api_negative @api_unauthorized_update
  Scenario: Api - Reject an unauthorized booking update
    Given AI-generated booking data is validated
    And user authenticates with the booking API
    And user creates booking "booking1" from "template 1"
    Then an "unauthorized booking update" is "rejected"
    And user verifies the booking "booking1" has its "original" details

  @api_negative @api_unauthorized_deletion
  Scenario: Api - Reject an unauthorized booking deletion
    Given AI-generated booking data is validated
    And user authenticates with the booking API
    And user creates booking "booking1" from "template 1"
    Then an "unauthorized booking deletion" is "rejected"
    And user verifies the booking "booking1" has its "original" details

  @api_negative @api_malformed_booking_json
  Scenario: Api - Reject malformed booking JSON
    Given AI-generated booking data is validated
    Then "malformed booking JSON" is "rejected"
