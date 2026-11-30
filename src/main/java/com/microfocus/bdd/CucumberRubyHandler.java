 /**
 *
 * Copyright 2021-2023 Open Text
 *
 * The only warranties for products and services of Open Text and
 * its affiliates and licensors (“Open Text”) are as may be set forth
 * in the express warranty statements accompanying such products and services.
 * Nothing herein should be construed as constituting an additional warranty.
 * Open Text shall not be liable for technical or editorial errors or
 * omissions contained herein. The information contained herein is subject
 * to change without notice.
 *
 * Except as specifically indicated otherwise, this document contains
 * confidential information and a valid license is required for possession,
 * use or copying. If this work is provided to the U.S. Government,
 * consistent with FAR 12.211 and 12.212, Commercial Computer Software,
 * Computer Software Documentation, and Technical Data for Commercial Items are
 * licensed to the U.S. Government under vendor's standard commercial license.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.microfocus.bdd;

import com.microfocus.bdd.api.*;
import io.cucumber.messages.types.Examples;
import io.cucumber.messages.types.Feature;
import io.cucumber.messages.types.FeatureChild;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.RuleChild;
import io.cucumber.messages.types.Scenario;
import io.cucumber.messages.types.Step;
import io.cucumber.messages.types.TableCell;
import io.cucumber.messages.types.TableRow;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class CucumberRubyHandler implements BddFrameworkHandler {
    // "features/a.feature:12:in `step text'", in a scenario outline "features/a.feature:16:9:in `step text'"
    // with the line of the Examples row before the line of the step
    private static final Pattern STEP_LOCATION = Pattern.compile("^.+\\.feature:(?:\\d+:)?(\\d+):in `(.*)'$");
    // the end of the testcase name of an Examples row: " : | cow1 | 450 | 26500 |)"
    private static final Pattern EXAMPLE_ROW = Pattern.compile(" : (\\|.*\\|)\\)$");

    private Element element;
    private String errorMessage;
    private String failedStep;
    private long failedStepLine;
    private int failedStepIndex = -1;
    private int nextStepIndex;
    private Status statusTag;
    private int outlineIndex;

    @Override
    public String getScenarioName(OctaneFeature feature, OctaneFeatureLocator... octaneFeatureLocator){
        String scenarioName = findScenarioName(feature);
        if (failedStepLine > 0) {
            int index = findStepIndex(feature.getGherkinDocument().getFeature().get(), failedStepLine);
            // the line tells repeated steps apart, unless the report was created from another version of the feature file
            if (index >= 0 && feature.getScenarios(scenarioName).stream().anyMatch(scenario ->
                    index < scenario.getSteps().size() && scenario.getSteps().get(index).getName().equals(failedStep))) {
                failedStepIndex = index;
            }
        }
        return scenarioName;
    }

    private String findScenarioName(OctaneFeature feature) {
        String testcaseNameInReport = element.getAttribute("name");
        String[] nameParts = testcaseNameInReport.split("\\(outline example", 2);
        if (nameParts.length == 2) {
            String testcaseName = nameParts[0].trim();
            for (FeatureChild fChild : feature.getGherkinDocument().getFeature().get().getChildren()) {
                if (fChild.getScenario().isPresent() &&
                        fChild.getScenario().get().getName().equals(testcaseName)) {
                    return getScenarioName(feature, fChild.getScenario().get(), testcaseNameInReport, nameParts[1]);
                }
                if (fChild.getRule().isPresent()) {
                    Rule rule = fChild.getRule().get();
                    for (RuleChild rChild : rule.getChildren()) {
                        if (rChild.getScenario().isPresent() &&
                                rChild.getScenario().get().getName().equals(testcaseName)) {
                            return getScenarioName(feature, rChild.getScenario().get(), testcaseNameInReport, nameParts[1]);
                        }
                    }
                }
            }
        } else {
            return testcaseNameInReport;
        }
        return "";
    }

    private String getScenarioName(OctaneFeature feature, Scenario scenario, String testcaseNameInReport, String example) {
        if (scenario.getExamples().isEmpty()) {
            return testcaseNameInReport;
        }
        outlineIndex = findOutlineIndex(feature, scenario, example);
        return scenario.getName();
    }

    // the first row with the values of the example that is not merged yet, so that rows with the same values are
    // merged in the order of the report
    private static int findOutlineIndex(OctaneFeature feature, Scenario outline, String example) {
        Matcher row = EXAMPLE_ROW.matcher(example);
        if (!row.find()) {
            return 0;
        }
        int index = 0;
        int firstMatch = 0;
        for (Examples examples : outline.getExamples()) {
            for (TableRow tableRow : examples.getTableBody()) {
                index++;
                String values = tableRow.getCells().stream().map(TableCell::getValue).collect(Collectors.joining(" | ", "| ", " |"));
                if (values.equals(row.group(1))) {
                    Optional<OctaneScenario> scenario = feature.findScenario(outline.getName(), index);
                    if (scenario.isPresent() && !scenario.get().isMerged()) {
                        return index;
                    }
                    firstMatch = firstMatch == 0 ? index : firstMatch;
                }
            }
        }
        return firstMatch;
    }

    @Override
    public OptionalInt getOutlineIndex() {
        return outlineIndex > 0 ? OptionalInt.of(outlineIndex) : OptionalInt.empty();
    }

    // the index of the step at the line among the steps of its scenario, which start with the steps of the backgrounds
    private static int findStepIndex(Feature feature, long line) {
        int backgroundSize = 0;
        for (FeatureChild child : feature.getChildren()) {
            if (child.getBackground().isPresent()) {
                int index = indexOf(child.getBackground().get().getSteps(), line);
                if (index >= 0) {
                    return index;
                }
                backgroundSize = child.getBackground().get().getSteps().size();
            }
            if (child.getScenario().isPresent()) {
                int index = indexOf(child.getScenario().get().getSteps(), line);
                if (index >= 0) {
                    return backgroundSize + index;
                }
            }
            if (child.getRule().isPresent()) {
                int ruleBackgroundSize = 0;
                for (RuleChild ruleChild : child.getRule().get().getChildren()) {
                    if (ruleChild.getBackground().isPresent()) {
                        int index = indexOf(ruleChild.getBackground().get().getSteps(), line);
                        if (index >= 0) {
                            return backgroundSize + index;
                        }
                        ruleBackgroundSize = ruleChild.getBackground().get().getSteps().size();
                    }
                    if (ruleChild.getScenario().isPresent()) {
                        int index = indexOf(ruleChild.getScenario().get().getSteps(), line);
                        if (index >= 0) {
                            return backgroundSize + ruleBackgroundSize + index;
                        }
                    }
                }
            }
        }
        return -1;
    }

    private static int indexOf(List<Step> steps, long line) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).getLocation().getLine() == line) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public String getName() {
        return "cucumber-ruby";
    }

    @Override
    public void setElement(Element element) {
        this.element = element;
        if (!element.getChildren().isEmpty()) {
            Element child = element.getChildren().get(0);
            if (child.getName().equals("failure")) {
                /* sample call stack
  <testcase classname="Some terse yet descriptive text of what is desired like bla bla 3 examples" name="feeding a cow &lt;name&gt; yum yum yum (outline example : | cow1 | 450 | 26500 |)" time="0.007322">
    <failure message="failed feeding a cow &lt;name&gt; yum yum yum (outline example : | cow1 | 450 | 26500 |)" type="failed">
      <![CDATA[Scenario Outline: feeding a cow <name> yum yum yum

Example row: | cow1 | 450 | 26500 |

Message:
]]>
      <![CDATA[error (RuntimeError)
./features/step_definitions/gherkin_sample.rb:48:in `nil'
features/gherkin_sample.feature:48:42:in `the cow weighs 450 kg']]>
    </failure>
    <system-out>
      <![CDATA[]]>
    </system-out>
    <system-err>
      <![CDATA[]]>
    </system-err>
  </testcase>

                 */

                errorMessage = child.getText();
                statusTag = Status.FAILED;
                if (errorMessage != null && !errorMessage.isEmpty()) {
                    Matcher location = STEP_LOCATION.matcher(findLastNonEmptyLine(errorMessage));
                    if (location.find()) {
                        failedStepLine = Long.parseLong(location.group(1));
                        failedStep = location.group(2);
                    }
                }
            } else if (child.getName().equals("skipped")) {
                statusTag = Status.SKIPPED;
            }
        }
    }

    private String findLastNonEmptyLine(String message) {
        LinesBottomUpIterator iter = new LinesBottomUpIterator(message);
        while(iter.hasNext()) {
            String line = iter.next();
            if (!line.isEmpty()) {
                return line;
            }
        }
        return "";
    }

    @Override
    public void fillStep(OctaneStep octaneStep) {
        int stepIndex = nextStepIndex++;
        if (statusTag == null) {
            octaneStep.setStatus(Status.PASSED);
        } else if (statusTag.equals(Status.FAILED) && failedStep != null) {
            if (failedStepIndex >= 0 ? stepIndex == failedStepIndex : octaneStep.getName().equals(failedStep)) {
                octaneStep.setStatus(Status.FAILED);
                octaneStep.setErrorMessage(errorMessage);
            } else {
                octaneStep.setStatus(Status.PASSED);
            }
        } else if (statusTag.equals(Status.SKIPPED)) {
            octaneStep.setStatus(Status.SKIPPED);
        } else {
            // e.g. a hook failed: do not report the failed scenario as passed
            System.err.println("Scenario \"" + element.getAttribute("name")
                    + "\" failed outside its steps, its steps are reported as skipped");
            octaneStep.setStatus(Status.SKIPPED);
        }
    }

    @Override
    public String getTestCaseElementName() {
        return "testcase";
    }

    @Override
    public Optional<String> getFeatureName(OctaneFeatureLocator... octaneFeatureLocator) {
        return Optional.ofNullable(element.getAttribute("classname"));
    }

    @Override
    public Optional<String> getFeatureFile() {
        return Optional.empty();
    }
}
