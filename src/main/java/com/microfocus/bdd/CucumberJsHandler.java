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
import io.cucumber.messages.types.FeatureChild;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.RuleChild;
import io.cucumber.messages.types.Scenario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads a testcase of the built-in junit formatter of Cucumber-js. The testcase is named
 * "[rule - ]scenario[ - examples - #e.r[: pickle name]]" and its system-out has one
 * "keyword step text....status" line per step. Step durations are not reported.
 */
public class CucumberJsHandler implements BddFrameworkHandler {
    private static final Pattern STEP_RESULT = Pattern.compile(".+\\.\\.(passed|failed|skipped|pending|undefined|ambiguous|unknown)");

    private Element element;
    private List<String> stepResults;
    private String failure;
    private boolean failedOutsideSteps;
    private int nextStepResult;
    private int outlineIndex;

    @Override
    public String getName() {
        return "cucumber-js";
    }

    @Override
    public void setElement(Element element) {
        this.element = element;
        List<String> lines = element.getChild("system-out")
                .map(systemOut -> Arrays.stream(systemOut.getText().split("\n")).map(String::trim)
                        .filter(line -> !line.isEmpty()).collect(Collectors.toList()))
                .orElse(new ArrayList<>());
        stepResults = lines.stream().allMatch(line -> STEP_RESULT.matcher(line).matches()) ? lines : new ArrayList<>();
        failure = element.getChild("failure")
                .map(f -> f.getText().isEmpty() && f.getAttribute("message") != null ? f.getAttribute("message") : f.getText())
                .orElse(null);
        // e.g. a hook failed: the testcase failed, but none of its steps
        failedOutsideSteps = (element.getChild("failure").isPresent() || element.getChild("error").isPresent())
                && stepResults.stream().noneMatch(line -> toStatus(line) == Status.FAILED);
        nextStepResult = 0;
        outlineIndex = 0;
    }

    @Override
    public Optional<String> getFeatureName(OctaneFeatureLocator... octaneFeatureLocator) {
        return Optional.ofNullable(element.getAttribute("classname"));
    }

    @Override
    public Optional<String> getFeatureFile() {
        return Optional.empty();
    }

    /**
     * @return the name of the scenario or scenario outline that the testcase is named after, null if there is none
     */
    @Override
    public String getScenarioName(OctaneFeature feature, OctaneFeatureLocator... octaneFeatureLocator) {
        Optional<OctaneScenario> scenario = findScenario(feature);
        outlineIndex = scenario.map(OctaneScenario::getOutlineIndex).orElse(0);
        return scenario.map(OctaneScenario::getName).orElse(null);
    }

    @Override
    public OptionalInt getOutlineIndex() {
        return outlineIndex > 0 ? OptionalInt.of(outlineIndex) : OptionalInt.empty();
    }

    private Optional<OctaneScenario> findScenario(OctaneFeature feature) {
        String name = element.getAttribute("name");
        for (FeatureChild child : feature.getGherkinDocument().getFeature().get().getChildren()) {
            if (child.getScenario().isPresent()) {
                Optional<OctaneScenario> scenario = findScenario(feature, name, "", child.getScenario().get());
                if (scenario.isPresent()) {
                    return scenario;
                }
            }
            if (child.getRule().isPresent()) {
                Rule rule = child.getRule().get();
                for (RuleChild ruleChild : rule.getChildren()) {
                    if (ruleChild.getScenario().isPresent()) {
                        Optional<OctaneScenario> scenario = findScenario(feature, name, rule.getName(), ruleChild.getScenario().get());
                        if (scenario.isPresent()) {
                            return scenario;
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<OctaneScenario> findScenario(OctaneFeature feature, String name, String ruleName, Scenario scenario) {
        String scenarioName = join(ruleName, scenario.getName());
        if (scenario.getExamples().isEmpty()) {
            return scenarioName.equals(name) ? feature.findScenario(scenario.getName(), 0) : Optional.empty();
        }
        int outlineIndex = 0;
        for (int e = 0; e < scenario.getExamples().size(); e++) {
            Examples examples = scenario.getExamples().get(e);
            for (int r = 0; r < examples.getTableBody().size(); r++) {
                outlineIndex++;
                String exampleName = join(scenarioName, examples.getName(), "#" + (e + 1) + "." + (r + 1));
                if (name.equals(exampleName) || name.startsWith(exampleName + ": ")) {
                    return feature.findScenario(scenario.getName(), outlineIndex);
                }
            }
        }
        return Optional.empty();
    }

    private static String join(String... names) {
        return Arrays.stream(names).filter(name -> !name.isEmpty()).collect(Collectors.joining(" - "));
    }

    /**
     * Sets the status of the step from the next step line.
     */
    @Override
    public void fillStep(OctaneStep octaneStep) {
        if (failedOutsideSteps) {
            System.err.println("Scenario \"" + element.getAttribute("name")
                    + "\" failed outside its steps, its steps are reported as skipped");
            octaneStep.setStatus(Status.SKIPPED);
            return;
        }
        String stepResult = nextStepResult < stepResults.size() ? stepResults.get(nextStepResult++) : "";
        if (!stepResult.startsWith(octaneStep.getCompleteStepName() + "..")) {
            System.err.println("Step \"" + octaneStep.getCompleteStepName() + "\" of scenario \""
                    + element.getAttribute("name") + "\" is not in the report, it is reported as skipped");
            octaneStep.setStatus(Status.SKIPPED);
            return;
        }
        octaneStep.setStatus(toStatus(stepResult));
        if (octaneStep.getStatus() == Status.FAILED) {
            octaneStep.setErrorMessage(failure == null || failure.isEmpty()
                    ? "The step is " + stepResult.substring(stepResult.lastIndexOf('.') + 1) : failure);
        }
    }

    private static Status toStatus(String stepResult) {
        switch (stepResult.substring(stepResult.lastIndexOf('.') + 1)) {
            case "passed":
                return Status.PASSED;
            case "skipped":
            case "unknown":
                return Status.SKIPPED;
            default:
                return Status.FAILED;
        }
    }

    @Override
    public String getTestCaseElementName() {
        return "testcase";
    }
}