Feature: Latest hooks

  @failing-before-hook
  Scenario: Before hook fails
    Given a passing step
    Then a final passing step

  @failing-after-hook
  Scenario: After hook fails
    Given a passing step
    Then a final passing step
