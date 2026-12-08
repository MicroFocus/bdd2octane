@BSPID2001REV0.1.0
Feature: Latest basics

  Background:
    Given the background is ready

  Scenario: All steps pass
    Given a passing step
    When another passing step
    Then a final passing step

  Scenario: Middle step fails
    Given a passing step
    When a step that fails with "middle step failure"
    Then a final passing step

  Scenario: Step raises an error
    Given a passing step
    When a step that raises an error
    Then a final passing step

  Scenario: Undefined step
    Given a passing step
    When a step without any definition
    Then a final passing step

  Scenario: Pending step
    Given a passing step
    When a pending step
    Then a final passing step

  Scenario: Ambiguous step
    Given a passing step
    When an ambiguous step
    Then a final passing step

  Scenario: Skipped scenario
    Given a passing step
    When a step that skips the scenario
    Then a final passing step

  Scenario: Repeated identical steps
    Given a passing step
    When the counter is incremented
    And the counter is incremented
    Then a final passing step

  Scenario: Data table and doc string
    Given the following cucumbers:
      | colour | count |
      | green  | 3     |
      | red    | 1     |
    And the following note:
      """
      Line one with <xml> & "quotes"
      Line two
      """
    Then the cucumber count is 4

  Scenario: Shared scenario name
    Given a passing step
    Then a final passing step
