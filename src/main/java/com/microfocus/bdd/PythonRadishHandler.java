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

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PythonRadishHandler implements BddFrameworkHandler {
    private static final Pattern scenarioOutLineSuffixPattern = Pattern.compile("\\s-\\srow\\s\\d+"); // pattern "- row 0" or "- row 1"

    private Element element;
    private List<String> errorSteps; //report may contains only 1 error step
    // the failure lists the executed steps, the failed one is the last: it can repeat an earlier step
    private int errorStepOccurrence;
    private int errorStepMatches;
    private Boolean isSkippedElement;
    private String errorMessage;

    @Override
    public String getName() {
        return "python-radish";
    }

    @Override
    public void setElement(Element element) {
        this.element = element;
        // add logic for failed message check
        errorSteps = new ArrayList<>();
        errorStepMatches = 0;
        isSkippedElement = false;
        if(!element.getChildren().isEmpty()) {
            for(Element stepElement: element.getChildren()) {
                if(stepElement.getName().equals("failure")) {
                    String errorStep = stepElement.getAttribute("message");
                    errorSteps.add(errorStep);
                    errorMessage = stepElement.getText();
                    errorStepOccurrence = (int) Arrays.stream(errorMessage.split("\n")).filter(line -> line.equals(errorStep)).count();
                }else if(stepElement.getName().equals("skipped")){
                    isSkippedElement = true;
                }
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
        //two cases: with outline/without outline
        String elementScenarioName = element.getAttribute("name");
        Matcher scenarioOutLineSuffixMatcher = scenarioOutLineSuffixPattern.matcher(elementScenarioName);
        if (scenarioOutLineSuffixMatcher.find()) {
            //if it contains outline
            //feature.gherkinDocument.feature.children
            String elementScenarioRow = scenarioOutLineSuffixMatcher.group();
            //remove - row 0
            String elementScenarioNameWithoutRow = elementScenarioName.replace(elementScenarioRow, "");
            return skipIfFailedStepIsNotFound(feature, elementScenarioNameWithoutRow);
        }
        return skipIfFailedStepIsNotFound(feature, elementScenarioName);
    }

    // a failed scenario is never reported as passed: if its failed step is not in the feature file, e.g. the file changed after the run, all its steps are skipped
    private String skipIfFailedStepIsNotFound(OctaneFeature feature, String scenarioName) {
        if (!errorSteps.isEmpty()) {
            List<OctaneScenario> scenarios = feature.getScenarios(scenarioName);
            // Bdd2Octane fills the only scenario with the name, or else the first one that is not merged yet, e.g. the next Examples row
            Optional<OctaneScenario> scenario = scenarios.size() == 1
                    ? Optional.of(scenarios.get(0)) : scenarios.stream().filter(s -> !s.isMerged()).findFirst();
            String errorStep = errorSteps.get(errorSteps.size() - 1);
            if (scenario.isPresent() && scenario.get().getSteps().stream()
                    .filter(step -> step.getCompleteStepName().equals(errorStep)).count() < Math.max(errorStepOccurrence, 1)) {
                System.err.println("Scenario \"" + element.getAttribute("name")
                        + "\" failed, but its failed step is not found in the feature file, its steps are reported as skipped");
                isSkippedElement = true;
            }
        }
        return scenarioName;
    }

    @Override
    public void fillStep(OctaneStep octaneStep) {
        //set each step passed/failed/skipped
        if(isSkippedElement) {
            octaneStep.setStatus(Status.SKIPPED);
            return;
        }

        String stepName = octaneStep.getCompleteStepName();
        if (errorSteps.contains(stepName) && ++errorStepMatches >= errorStepOccurrence) {
            octaneStep.setStatus(Status.FAILED);
            octaneStep.setErrorMessage(errorMessage);
            return;
        }

        octaneStep.setStatus(Status.PASSED);
    }

    @Override
    public String getTestCaseElementName() {
        return "testcase";
    }
}
