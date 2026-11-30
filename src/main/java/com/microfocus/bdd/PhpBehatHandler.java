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

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class PhpBehatHandler implements BddFrameworkHandler {
    // the name of an Examples row: the outline name with the values of the row, and the number of the row among the run rows
    private static final Pattern EXAMPLE_ROW = Pattern.compile("^(.*) #\\d+$");

    private Element element;
    private String status;
    // the message of a failed, undefined or pending step starts with the step: "When a step: error"
    private String failedStep;
    private String errorMessage;
    // the failure of a hook before the steps ("setup") or after them ("teardown")
    private String hookFailure;
    private boolean hookFailureAfterSteps;
    private int stepCount;
    private int nextStep;
    private int outlineIndex;

    @Override
    public String getName() {
        return "php-behat";
    }

    @Override
    public void setElement(Element element) {
        this.element = element;
        this.status = element.getAttribute("status");
        for (Element child : element.getChildren()) {
            String type = child.getAttribute("type");
            if (!child.getName().equals("failure") && !child.getName().equals("error")) {
                continue;
            }
            if ("setup".equals(type) || "teardown".equals(type)) {
                if (hookFailure == null) {
                    hookFailure = child.getAttribute("message");
                    hookFailureAfterSteps = "teardown".equals(type);
                }
            } else if (failedStep == null) {
                failedStep = child.getAttribute("message");
                errorMessage = child.getName().equals("error") ? type + ": " + failedStep : failedStep;
            }
        }
    }

    @Override
    public Optional<String> getFeatureName(OctaneFeatureLocator... octaneFeatureLocator) {
        return Optional.of(element.getAttribute("classname"));
    }

    @Override
    public Optional<String> getFeatureFile() {
        return Optional.empty();
    }

    @Override
    public String getScenarioName(OctaneFeature feature, OctaneFeatureLocator... octaneFeatureLocator) {
        String scenarioName = findScenarioName(feature);
        if (scenarioName != null && hookFailure != null && failedStep == null) {
            List<OctaneScenario> scenarios = feature.getScenarios(scenarioName);
            stepCount = scenarios.isEmpty() ? 0 : scenarios.get(0).getSteps().size();
            if (!scenarios.isEmpty() && stepCount == 0) {
                throw new IllegalStateException("Scenario \"" + element.getAttribute("name") + "\" failed outside its steps ("
                        + hookFailure + "), and has no step to report the failure");
            }
        }
        return scenarioName;
    }

    private String findScenarioName(OctaneFeature feature) {
        String elementName = element.getAttribute("name");
        if (!feature.getScenarios(elementName).isEmpty()) {
            return elementName;
        }
        Matcher row = EXAMPLE_ROW.matcher(elementName);
        if (row.matches()) {
            Optional<OctaneScenario> scenario = findRow(feature, row.group(1));
            if (scenario.isPresent()) {
                outlineIndex = scenario.get().getOutlineIndex();
                return scenario.get().getName();
            }
        }
        for (OctaneScenario scenario : feature.getScenarios()) {
            if (elementName.startsWith(scenario.getName())) {
                return scenario.getName();
            }
        }
        return null;
    }

    // the rows with the name are told apart by the failed step, and then by the order of the report
    private Optional<OctaneScenario> findRow(OctaneFeature feature, String name) {
        List<OctaneScenario> rows = feature.getScenarios().stream()
                .filter(scenario -> scenario.getOutlineIndex() > 0 && scenario.getOutlineName().equals(name))
                .sorted(Comparator.comparingInt(OctaneScenario::getOutlineIndex))
                .collect(Collectors.toList());
        if (rows.stream().anyMatch(this::hasFailedStep)) {
            rows = rows.stream().filter(this::hasFailedStep).collect(Collectors.toList());
        }
        Optional<OctaneScenario> unmerged = rows.stream().filter(scenario -> !scenario.isMerged()).findFirst();
        return unmerged.isPresent() ? unmerged : rows.stream().findFirst();
    }

    private boolean hasFailedStep(OctaneScenario scenario) {
        return scenario.getSteps().stream().anyMatch(this::isFailedStep);
    }

    private boolean isFailedStep(OctaneStep step) {
        String stepName = step.getCompleteStepName();
        return failedStep != null && (failedStep.equals(stepName) || failedStep.startsWith(stepName + ": "));
    }

    @Override
    public OptionalInt getOutlineIndex() {
        return outlineIndex > 0 ? OptionalInt.of(outlineIndex) : OptionalInt.empty();
    }

    @Override
    public void fillStep(OctaneStep octaneStep) {
        int step = nextStep++;
        if (hookFailure != null && failedStep == null && step == (hookFailureAfterSteps ? stepCount - 1 : 0)) {
            octaneStep.setStatus(Status.FAILED);
            octaneStep.setErrorMessage(hookFailure);
        } else if (status.equalsIgnoreCase(Status.PASSED.toString())) {
            octaneStep.setStatus(Status.PASSED);
        } else if (failedStep != null) {
            if (isFailedStep(octaneStep)) {
                octaneStep.setStatus(Status.FAILED);
                octaneStep.setErrorMessage(errorMessage);
            } else {
                octaneStep.setStatus(Status.PASSED);
            }
        } else {
            octaneStep.setStatus(Status.SKIPPED);
        }
    }

    @Override
    public String getTestCaseElementName() {
        return "testcase";
    }
}
