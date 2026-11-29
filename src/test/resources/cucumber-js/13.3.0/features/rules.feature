Feature: Latest rules

  Background:
    Given the background is ready

  Rule: First rule
    Background:
      Given a rule background step

    Scenario: Rule scenario fails
      Given a passing step
      Then a step that fails with "rule failure"

  Rule: Second rule
    Scenario: Rule scenario passes
      Given a passing step
      Then a final passing step
