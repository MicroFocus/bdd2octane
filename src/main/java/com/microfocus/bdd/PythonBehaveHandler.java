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
import io.cucumber.messages.types.FeatureChild;
import io.cucumber.messages.types.Scenario;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PythonBehaveHandler implements BddFrameworkHandler {
    // a step in the scenario text of system-out: "    Given a step ... passed in 0.001s"
    private static final Pattern STEP_RESULT = Pattern.compile("^\\s*(.+) \\.\\.\\. (\\w+)(?: in (\\d+(?:\\.\\d+)?)s)?$");
    // the end of the name of an Examples row, e.g. " -- @2.1 Many" for the first row of the second Examples
    private static final Pattern EXAMPLE_ROW = Pattern.compile("^ -- @(\\d+)\\.(\\d+)(?: .*)?$");
    private static final List<String> FAILED_STATUSES = Arrays.asList("failed", "error", "hook_error", "undefined", "pending", "cleanup_error");

    private Element element;
    private String errorMessage;
    private Optional<String> featureFilePath = Optional.empty();
    private Optional<String> failedStepName = Optional.empty();
    private boolean isSkipped = false;
    private final List<MatchResult> stepResults = new ArrayList<>();
    private int nextStepResult;
    // the step result that reports a failure outside the steps, e.g. of a before_scenario or after_scenario hook
    private int hookFailureResult = -1;
    private String hookFailureMessage;
    private boolean hookFailureReported;
    private int outlineIndex;

    @Override
    public String getName() {
        return "python-behave";
    }

    @Override
    public void setElement(Element element) {
        this.element = element;

        if (!element.getChildren().isEmpty()) {
            Element child = element.getChildren().get(0);
            if (child.getName().equals("failure") || child.getName().equals("error")) {
                errorMessage = child.getText();
                featureFilePath = findFeatureFile(errorMessage);
                failedStepName = findFailedStepName(errorMessage);
            } else if (child.getName().equals("skipped")) {
                isSkipped = true;
            }
        }
        element.getChild("system-out").ifPresent(systemOut -> {
            String text = systemOut.getText();
            int end = text.indexOf("@scenario.end");
            // the steps are in the scenario text, before the captured output
            for (String line : (end < 0 ? text : text.substring(0, end)).split("\n")) {
                Matcher stepResult = STEP_RESULT.matcher(line);
                if (stepResult.matches()) {
                    stepResults.add(stepResult.toMatchResult());
                }
            }
        });
        if (errorMessage != null && !failedStepName.isPresent()
                && stepResults.stream().noneMatch(stepResult -> FAILED_STATUSES.contains(stepResult.group(2)))) {
            // the failure is reported on the first step that did not pass, or on the last step if all of them passed
            String message = element.getChildren().get(0).getAttribute("message");
            hookFailureMessage = message == null ? errorMessage : message + "\n" + errorMessage;
            for (hookFailureResult = 0; hookFailureResult < stepResults.size() - 1; hookFailureResult++) {
                if (!stepResults.get(hookFailureResult).group(2).equals("passed")) {
                    break;
                }
            }
        }
    }

    private Optional<String> findFeatureFile(String wholeMessage) {
        String[] lines = wholeMessage.split("\n");
        for (String line : lines) {
            if (line.trim().startsWith("Location")) {
                return Optional.of(line.split(":")[1].trim());
            }
        }
        return Optional.empty();
    }

    private Optional<String> findFailedStepName(String wholeMessage) {
        String[] lines = wholeMessage.split("\n");
        for (String line : lines) {
            if (line.trim().startsWith("Failing step:")) {
                return Optional.of(line.split("\\s\\.\\.\\.\\s|Failing step:\\s")[1].trim());
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> getFeatureName(OctaneFeatureLocator... octaneFeatureLocator) {
        String featureNameWithFileName = element.getAttribute("classname");
        return Optional.of(featureNameWithFileName.substring(featureNameWithFileName.indexOf(".") + 1));
    }

    @Override
    public Optional<String> getFeatureFile() {
        return featureFilePath;
    }

    @Override
    public String getScenarioName(OctaneFeature feature, OctaneFeatureLocator... octaneFeatureLocator) {
        String scenarioName = findScenarioName(feature);
        if (hookFailureMessage != null && scenarioName != null && !feature.getScenarios(scenarioName).isEmpty()
                && feature.getScenarios(scenarioName).stream().allMatch(scenario -> scenario.getSteps().isEmpty())) {
            throw new IllegalStateException("Scenario \"" + element.getAttribute("name") + "\" failed outside its steps ("
                    + hookFailureMessage.split("\n")[0] + "), and has no step to report the failure");
        }
        return scenarioName;
    }

    private String findScenarioName(OctaneFeature feature) {
        String sceName = element.getAttribute("name");
        if (!feature.getScenarios(sceName).isEmpty()) {
            return sceName;
        }
        for (OctaneScenario sce : feature.getScenarios()) {
            if (sceName.startsWith(sce.getOutlineName())) {
                Matcher row = EXAMPLE_ROW.matcher(sceName.substring(sce.getOutlineName().length()));
                if (row.matches()) {
                    outlineIndex = findOutlineIndex(feature, sce.getName(), Integer.parseInt(row.group(1)), Integer.parseInt(row.group(2)));
                }
                return (sce.getName());
            }
        }
        return null;
    }

    // the index of the row among the rows of all the Examples of the outline
    private static int findOutlineIndex(OctaneFeature feature, String outlineName, int examples, int row) {
        List<Scenario> scenarios = new ArrayList<>();
        for (FeatureChild child : feature.getGherkinDocument().getFeature().get().getChildren()) {
            child.getScenario().ifPresent(scenarios::add);
            child.getRule().ifPresent(rule -> rule.getChildren().forEach(ruleChild -> ruleChild.getScenario().ifPresent(scenarios::add)));
        }
        for (Scenario scenario : scenarios) {
            if (scenario.getName().equals(outlineName) && examples <= scenario.getExamples().size()
                    && row <= scenario.getExamples().get(examples - 1).getTableBody().size()) {
                return scenario.getExamples().subList(0, examples - 1).stream().mapToInt(e -> e.getTableBody().size()).sum() + row;
            }
        }
        return 0;
    }

    @Override
    public OptionalInt getOutlineIndex() {
        return outlineIndex > 0 ? OptionalInt.of(outlineIndex) : OptionalInt.empty();
    }

    @Override
    public void fillStep(OctaneStep octaneStep) {
        for (int i = nextStepResult; i < stepResults.size(); i++) {
            if (stepResults.get(i).group(1).equals(octaneStep.getCompleteStepName())) {
                nextStepResult = i + 1;
                fillStep(octaneStep, stepResults.get(i), i == hookFailureResult);
                return;
            }
        }
        if (hookFailureMessage != null && !hookFailureReported) {
            // the report has no result of the step, e.g. without the scenario text in system-out
            hookFailureReported = true;
            octaneStep.setStatus(Status.FAILED);
            octaneStep.setErrorMessage(hookFailureMessage);
            return;
        }
        if (isSkipped) {
            octaneStep.setStatus(Status.SKIPPED);
            return;
        }
        if (failedStepName.isPresent()) {
            String stepName = octaneStep.getCompleteStepName();
            if (stepName.equals(failedStepName.get())) {
                octaneStep.setStatus(Status.FAILED);
                octaneStep.setErrorMessage(errorMessage);
            } else {
                octaneStep.setStatus(Status.PASSED);
            }
        } else {
            octaneStep.setStatus(Status.PASSED);
        }
    }

    private void fillStep(OctaneStep octaneStep, MatchResult stepResult, boolean hookFailure) {
        if (stepResult.group(3) != null) {
            // the duration of an Octane step is in nanoseconds
            octaneStep.setDuration(Math.round(Double.parseDouble(stepResult.group(3)) * 1_000_000_000));
        }
        String status = stepResult.group(2);
        if (hookFailure) {
            hookFailureReported = true;
            octaneStep.setStatus(Status.FAILED);
            octaneStep.setErrorMessage(hookFailureMessage);
        } else if (status.equals("passed")) {
            octaneStep.setStatus(Status.PASSED);
        } else if (FAILED_STATUSES.contains(status)) {
            octaneStep.setStatus(Status.FAILED);
            octaneStep.setErrorMessage(errorMessage != null ? errorMessage : "The step is " + status);
        } else {
            octaneStep.setStatus(Status.SKIPPED);
        }
    }

    @Override
    public String getTestCaseElementName() {
        return "testcase";
    }
}
