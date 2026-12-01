Feature: Latest outlines

  Background:
    Given the background is ready

  Scenario Outline: Eating <eat> of <start> cucumbers
    Given there are <start> cucumbers
    When I eat <eat> cucumbers
    Then I should have <left> cucumbers

    Examples: Few
      | start | eat | left |
      | 12    | 5   | 7    |
      | 20    | 5   | 14   |

    Examples: Many
      | start | eat | left |
      | 100   | 1   | 99   |
      | 12    | 5   | 8    |

  Scenario: Shared scenario name
    Given a passing step
    Then a step that fails with "same name in another feature"

  Scenario Outline: Counting cucumbers
    Given there are <count> cucumbers
    Then the cucumber count is <count>

    Examples:
      | count |
      | 3     |
