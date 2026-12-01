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
import io.cucumber.messages.types.TableRow;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

 public class CucumberJvmHandler implements BddFrameworkHandler {
    // a step result that the junit plugin writes to system-out: "Given a step...........passed"
    private static final Pattern STEP_RESULT = Pattern.compile(".+\\.\\.(passed|failed|skipped|pending|undefined|ambiguous|unknown)");
    private static final List<String> FAILED_STATUSES = Arrays.asList("failed", "pending", "undefined", "ambiguous");
    // the location of the scenario that the pretty plugin writes to system-out: "# classpath:features/a.feature:12"
    private static final Pattern SCENARIO_LOCATION = Pattern.compile("# (\\S+?\\.feature):(\\d+)");
    // the numbers of the Examples and of the row at the end of the name of an Examples row: "#1.2", "#1.2: pickle name"
    private static final Pattern EXAMPLE_ROW = Pattern.compile("#(\\d+)\\.(\\d+)(?:: .*)?$");
    private static final Pattern UNDEFINED_STEP = Pattern.compile("The step [\"'](.*)[\"'] is undefined");
    private static final Pattern AMBIGUOUS_STEP = Pattern.compile("^\"(.*)\" matches more than one step definition");
    // Surefire 3.5.3 and later write the class of the runner as classname
    private static final Pattern CLASS_NAME = Pattern.compile("[\\w$]+(\\.[\\w$]+)*");

    private Element element;
    private String errorMessage;
    private String failedStep;
    private String featureFile;
    private String failedLineNum;
    private boolean isSkipped = false;
    private String systemErrors;
    private final List<String> stepResults = new ArrayList<>();
    // the message of the failure or error element
    private String failureMessage;
    private long scenarioLine;
    private int nextStep;
    private int outlineIndex;

    @Override
    public String getName() {
        return "cucumber-jvm";
    }

    @Override
    public void setElement(Element element) {
        this.element = element;
        readFailure();
        element.getChild("system-out").ifPresent(systemOut -> {
            String text = systemOut.getText();
            List<String> lines = Arrays.stream(text.split("\n")).map(String::trim).filter(line -> !line.isEmpty())
                    .collect(Collectors.toList());
            if (!lines.isEmpty() && lines.stream().allMatch(line -> STEP_RESULT.matcher(line).matches())) {
                stepResults.addAll(lines);
            }
            Matcher location = SCENARIO_LOCATION.matcher(text);
            if (location.find()) {
                scenarioLine = Long.parseLong(location.group(2));
                if (featureFile == null && CLASS_NAME.matcher(element.getAttribute("classname")).matches()) {
                    featureFile = location.group(1);
                }
            }
        });
        Optional<Element> failure = element.getChildren().stream()
                .filter(child -> child.getName().equals("failure") || child.getName().equals("error")).findFirst();
        if (failure.isPresent()) {
            String text = failure.get().getText();
            String message = failure.get().getAttribute("message");
            failureMessage = text.isEmpty() && message != null ? message : text;
        }
    }

    private static String status(String stepResult) {
        return stepResult.substring(stepResult.lastIndexOf('.') + 1);
    }

    private void readFailure() {
        if (!element.getChildren().isEmpty()) {
            Element child = element.getChildren().get(0);
            String childName = child.getName();
            if (childName.equals("error") && ("io.cucumber.junit.UndefinedThrowable".equals(child.getAttribute("type")) ||
                    "io.cucumber.junit.UndefinedStepException".equals(child.getAttribute("type")) ||
                    "io.cucumber.junit.platform.engine.UndefinedStepException".equals(child.getAttribute("type")))) {
                /* sample error
                <error message="The step &quot;nothing happened&quot; is undefined" type="io.cucumber.junit.UndefinedThrowable">io.cucumber.junit.UndefinedThrowable: The step &quot;nothing happened&quot; is undefined</error>
                <error message="The step &apos;yet another action&apos; is undefined" type="io.cucumber.junit.UndefinedStepException">(for version io.cucumber 7.0.0)
                */

                errorMessage = child.getAttribute("message");
                Matcher undefinedStep = UNDEFINED_STEP.matcher(errorMessage);
                if (undefinedStep.find()) {
                    failedStep = undefinedStep.group(1);
                } else {
                    int firstIndex = errorMessage.indexOf('\"');
                    int lastIndex = errorMessage.lastIndexOf('\"');
                    failedStep = errorMessage.substring(firstIndex + 1, lastIndex);
                }
                return;
            }
            if ("io.cucumber.core.runner.AmbiguousStepDefinitionsException".equals(child.getAttribute("type"))) {
                // the ambiguous step did not run, the stack trace has no location of it
                errorMessage = child.getText();
                Matcher ambiguousStep = AMBIGUOUS_STEP.matcher(String.valueOf(child.getAttribute("message")));
                if (ambiguousStep.find()) {
                    failedStep = ambiguousStep.group(1);
                }
            } else if (childName.equals("failure") || childName.equals("error")) {

                /* sample call stack
StackTrace:
java.lang.AssertionError
	at org.junit.Assert.fail(Assert.java:87)
	at org.junit.Assert.assertTrue(Assert.java:42)
	at org.junit.Assert.assertTrue(Assert.java:53)
	at hellocucumber.failed.StepDefinitions.the_following_people_exist(StepDefinitions.java:12)
	at ✽.the following people exist:(file:///C:/junit2octane/src/test/resources/features/robustgherkin.feature:14)

                 */

                errorMessage = child.getText();
                String lastLine = findLastNonEmptyLine(errorMessage);
                if (lastLine != null && (lastLine.startsWith("at ✽.") || lastLine.startsWith("at ?.") || lastLine.startsWith("at ."))) {
                    extractFeatureFilePath(lastLine);
                } else {
                    Optional<String> optionalString = findFirstStarLine(errorMessage);
                    if (optionalString.isPresent()) {
                        extractFeatureFilePath(optionalString.get());
                    } else {
                        Optional<Element> optionalSystemOut = element.getChild("system-out");
                        String failureMessage = child.getAttribute("message");
                        String failureType = child.getAttribute("type");
                        if (optionalSystemOut.isPresent()) {
                            Element systemOut = optionalSystemOut.get();
                            errorMessage = systemOut.getText();
                            String failedLine = null;
                            int indexOfPeriod = 0;
                            for (String line : getLinesBottomUp(errorMessage)) {
                                if (line.startsWith("at ") && line.endsWith(")")) {
                                    indexOfPeriod = line.indexOf('.');
                                    if (indexOfPeriod != -1) {
                                        failedLine = line;
                                        break;
                                    }
                                }
                            }
                            if (failedLine == null) {
                                isSkipped = true;
                                return;
                            }
                            int startOfFileLocation = failedLine.lastIndexOf("(");
                            failedStep = failedLine.substring(indexOfPeriod + 1, startOfFileLocation);
                            featureFile = failedLine.substring(startOfFileLocation + 1, failedLine.lastIndexOf(')'));
                            int lineNumIndex = featureFile.lastIndexOf(':');
                            failedLineNum = featureFile.substring(lineNumIndex + 1);
                            featureFile = featureFile.substring(0, lineNumIndex);
                        } else if (failureMessage != null && failureType != null) {
                            failedStep = findFirstUndefinedLine(errorMessage);
                        }

                    }
                }
            } else if (childName.equals("skipped")) {
                isSkipped = true;
            }
            systemErrors = element.getChildren().stream().filter(elm->"system-err".equalsIgnoreCase(elm.getName()))
                    .map(Element::getText).collect(Collectors.joining("\n"));

        }
    }

    private String findLastNonEmptyLine(String message) {
        for (String line : getLinesBottomUp(message)) {
            if (!line.isEmpty()) {
                return line;
            }
        }
        return null;
    }

    private Optional<String> findFirstStarLine(String message) {
        for (String line : getLines(message)) {
            if (line.startsWith("at ✽.") || line.startsWith("at ?.") || line.startsWith("at .")) {
                return Optional.of(line);
            }
        }
        return Optional.empty();
    }

    private String findFirstUndefinedLine(String message) {
        for (String line : getLines(message)) {
            Pattern pattern = Pattern.compile("^\\w+\\s*");
            if (line.endsWith("undefined")) {
                Matcher matcher = pattern.matcher(line.split("\\.*undefined$")[0]);
                return matcher.replaceFirst("");
            } else if (line.endsWith("skipped")) {
                Matcher matcher = pattern.matcher(line.split("\\.*skipped$")[0]);
                return matcher.replaceFirst("");
            }
        }
        return null;
    }

    private Iterable<String> getLinesBottomUp(String message) {
        return () -> new LinesBottomUpIterator(message);
    }

    private Iterable<String> getLines(String message) {
        return () -> new LinesIterator(message);
    }

    private void extractFeatureFilePath(String line) {
        int startOfFileLocation = line.lastIndexOf("(");
        failedStep = line.substring(line.indexOf(".") + 1, startOfFileLocation);
        featureFile = line.substring(startOfFileLocation + 1, line.lastIndexOf(')'));
        int lineNumIndex = featureFile.lastIndexOf(':');
        failedLineNum = featureFile.substring(lineNumIndex + 1);
        featureFile = featureFile.substring(0, lineNumIndex);
    }

    @Override
    public Optional<String> getFeatureName(OctaneFeatureLocator... octaneFeatureLocator) {
        String classname = element.getAttribute("classname");
        if (classname.isEmpty() || classname.equals("EMPTY_NAME") || classname.equals("Unknown")) {
            return Optional.empty();
        }
        if (octaneFeatureLocator != null && octaneFeatureLocator.length > 0) {
            Optional<OctaneFeature> octaneFeatureOpt;
            String classnamePart = classname;
            while (!classnamePart.isEmpty()) {
                try {
                    octaneFeatureOpt = octaneFeatureLocator[0].getOctaneFeatureByName(classnamePart);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
                if (octaneFeatureOpt.isPresent()) {
                    return Optional.of(classnamePart);
                }
                if (classnamePart.contains("-")) {
                    int lastIndex = classnamePart.lastIndexOf("-");
                    classnamePart = classnamePart.substring(0, lastIndex).trim();
                } else {
                    return Optional.of(findFeatureNameInName(octaneFeatureLocator[0]).orElse(classname));
                }
            }
        }
        return Optional.of(classname);
    }

    // Surefire 3.5.3 and later write the class of the runner as classname, then with the long naming strategy of JUnit 5
    // the name starts with the feature name: "Feature - Scenario"
    private Optional<String> findFeatureNameInName(OctaneFeatureLocator octaneFeatureLocator) {
        String name = element.getAttribute("name");
        for (int end = name.lastIndexOf(" - "); end > 0; end = name.lastIndexOf(" - ", end - 1)) {
            try {
                if (octaneFeatureLocator.getOctaneFeatureByName(name.substring(0, end)).isPresent()) {
                    return Optional.of(name.substring(0, end));
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> getFeatureFile() {
        return Optional.ofNullable(featureFile);
    }

    @Override
    public String getScenarioName(OctaneFeature feature, OctaneFeatureLocator... octaneFeatureLocator) {
        String scenarioName = findScenarioName(feature, octaneFeatureLocator);
        if (scenarioName != null) {
            outlineIndex = findOutlineIndex(feature, scenarioName);
            if (failureMessage != null && !reportsFailedStep(feature.getScenarios(scenarioName))) {
                // e.g. a hook or the setup of the test failed: the steps are reported as skipped, never as passed
                System.err.println("Scenario \"" + element.getAttribute("name")
                        + "\" failed outside its steps, its steps are reported as skipped");
                isSkipped = true;
                stepResults.clear();
            }
        }
        return scenarioName;
    }

    private boolean reportsFailedStep(List<OctaneScenario> scenarios) {
        if (!stepResults.isEmpty()) {
            return stepResults.stream().anyMatch(stepResult -> FAILED_STATUSES.contains(status(stepResult)));
        }
        return scenarios.stream().filter(scenario -> outlineIndex == 0 || scenario.getOutlineIndex() == outlineIndex)
                .anyMatch(scenario -> scenario.getSteps().stream().anyMatch(this::isFailedStep));
    }

    private int findOutlineIndex(OctaneFeature feature, String scenarioName) {
        List<Scenario> scenarios = new ArrayList<>();
        for (FeatureChild child : feature.getGherkinDocument().getFeature().get().getChildren()) {
            child.getScenario().ifPresent(scenarios::add);
            child.getRule().ifPresent(rule -> rule.getChildren().forEach(ruleChild -> ruleChild.getScenario().ifPresent(scenarios::add)));
        }
        return scenarios.stream().filter(scenario -> scenario.getName().equals(scenarioName)).findFirst()
                .map(scenario -> findOutlineIndex(scenario.getExamples())).orElse(0);
    }

    // the index of the row among the rows of all the Examples, by its numbers in the name or by its line in system-out
    private int findOutlineIndex(List<Examples> examples) {
        Matcher row = EXAMPLE_ROW.matcher(element.getAttribute("name"));
        boolean hasRowNumbers = row.find();
        int index = 0;
        for (int e = 0; e < examples.size(); e++) {
            List<TableRow> rows = examples.get(e).getTableBody();
            for (int r = 0; r < rows.size(); r++) {
                index++;
                if (hasRowNumbers ? Integer.parseInt(row.group(1)) == e + 1 && Integer.parseInt(row.group(2)) == r + 1
                        : rows.get(r).getLocation().getLine() == scenarioLine) {
                    return index;
                }
            }
        }
        return 0;
    }

    @Override
    public OptionalInt getOutlineIndex() {
        return outlineIndex > 0 ? OptionalInt.of(outlineIndex) : OptionalInt.empty();
    }

    private String findScenarioName(OctaneFeature feature, OctaneFeatureLocator... octaneFeatureLocator) {
        String sceName = element.getAttribute("name");
        if (!feature.getScenarios(sceName).isEmpty()) {
            return sceName;
        }
        for (OctaneScenario sce : feature.getScenarios()) {
            if (sceName.startsWith(sce.getOutlineName())) {
                return sce.getName();
            }
        }
        if (octaneFeatureLocator != null && octaneFeatureLocator.length != 0) {
            Optional<String> featureNameOpt = getFeatureName(octaneFeatureLocator);
            if (featureNameOpt.isPresent()) {
                String featureName = featureNameOpt.get();
                if (sceName.startsWith(featureName + " - ")) {
                    sceName = sceName.substring((featureName + " - ").length()).trim();
                    // check matching scenario after removing feature name from element
                    for (OctaneScenario sce : feature.getScenarios()) {
                        if (sceName.startsWith(sce.getOutlineName())) {
                            return sce.getName();
                        }
                    }
                }

                String sceNamePart = sceName;
                boolean hasDashSeperator = sceNamePart.contains("-");
                //start find matching scenario with removing last part after dash per iteration
                while (hasDashSeperator) {
                    for (FeatureChild fChild : feature.getGherkinDocument().getFeature().get().getChildren()) {
                        if (fChild.getScenario().isPresent() &&
                                fChild.getScenario().get().getName().equals(sceNamePart)) {
                            if (fChild.getScenario().get().getExamples().isEmpty()) {
                                return sceName;
                            } else {
                                return sceNamePart;
                            }
                        }
                        if (fChild.getRule().isPresent()) {
                            //check with scenarios under rule
                            Rule rule = fChild.getRule().get();
                            for (RuleChild rChild : rule.getChildren()) {
                                if (rChild.getScenario().isPresent() &&
                                        rChild.getScenario().get().getName().equals(sceNamePart)) {
                                    return sceNamePart;
                                }
                            }
                            //check with scenario under rule after removing rule part from element value
                            if(sceNamePart.startsWith(rule.getName() + " - ")){
                                String ruleScenarioPart = sceNamePart.substring((rule.getName() + " - ").length()).trim();
                                for (RuleChild rChild : rule.getChildren()) {
                                    if (rChild.getScenario().isPresent() &&
                                            rChild.getScenario().get().getName().equals(ruleScenarioPart)) {
                                        return ruleScenarioPart;
                                    }
                                }
                            }
                        }
                    }
                    //removing last part after dash for matching scenario, will run once without removing last part after dash
                    hasDashSeperator = sceNamePart.contains("-");
                    if(hasDashSeperator) {
                        int lastIndex = sceNamePart.lastIndexOf("-");
                        sceNamePart = sceNamePart.substring(0, lastIndex).trim();
                    }
                }
//                return sceName;
            }
        }
        return null;
    }

/*
    @Override
    public TestcaseMeta getTestcaseMeta(OctaneFeature octaneFeature) {
        String sceName = element.getAttribute("name");
        TestcaseMeta testCase = new TestcaseMeta();
        if (octaneFeature.getScenarios().containsKey(sceName)) {
            testCase.setTestcaseName(sceName);
            return testCase;
        }
        for (OctaneScenario sce : octaneFeature.getScenarios().values()) {
            if ("Scenario Outline".equals(sce.getScenarioType())) {
                if (sce.getOutlineName().equals(sceName)) {
                    testCase.setTestcaseName(sce.getName());
                    testCase.setOutlineIndex(sce.getOutlineIndex());
                    return testCase;
                } else if (sceName.startsWith(sce.getOutlineName())) {
                    String index = sceName.substring(sce.getOutlineName().length());
                    int i = Integer.parseInt(index.trim());
                    testCase.setTestcaseName(sce.getName());
                    testCase.setOutlineIndex(i);
                    return testCase;
                }
            }
        }
        return null;
    }
*/

    @Override
    public void fillStep(OctaneStep octaneStep) {
        int stepIndex = nextStep++;
        if (!stepResults.isEmpty() && (failureMessage != null || isSkipped)) {
            fillStepFromResult(octaneStep, stepIndex);
            return;
        }
        if (isSkipped) {
            octaneStep.setStatus(Status.SKIPPED);
            return;
        }
        if (failedStep == null) {
            octaneStep.setStatus(Status.PASSED);
            return;
        }
        if (isFailedStep(octaneStep)) {
            setFailed(octaneStep, errorMessage);
        } else {
            octaneStep.setStatus(Status.PASSED);
        }
    }

    private boolean isFailedStep(OctaneStep octaneStep) {
        return octaneStep.getName().equals(failedStep) || (octaneStep.getKeyword() + " " + octaneStep.getName()).equals(failedStep);
    }

    private void fillStepFromResult(OctaneStep octaneStep, int stepIndex) {
        String stepResult = stepIndex < stepResults.size() ? stepResults.get(stepIndex) : "";
        if (!stepResult.startsWith(octaneStep.getCompleteStepName() + "..")) {
            System.err.println("Step \"" + octaneStep.getCompleteStepName() + "\" of scenario \"" + element.getAttribute("name")
                    + "\" is not in the report, it is reported as skipped");
            octaneStep.setStatus(Status.SKIPPED);
            return;
        }
        String status = status(stepResult);
        if (status.equals("passed")) {
            octaneStep.setStatus(Status.PASSED);
        } else if (FAILED_STATUSES.contains(status)) {
            setFailed(octaneStep, failureMessage == null || failureMessage.isEmpty() ? "The step is " + status : failureMessage);
        } else {
            octaneStep.setStatus(Status.SKIPPED);
        }
    }

    private void setFailed(OctaneStep octaneStep, String message) {
        octaneStep.setStatus(Status.FAILED);
        if (octaneStep.getAddSystemErrors() && systemErrors != null && !systemErrors.isEmpty()) {
            octaneStep.setErrorMessage(message + "\n" +
                    "-------------------------------\n" +
                    "SYSTEM-ERRORS:\n" + systemErrors);
        } else {
            octaneStep.setErrorMessage(message);
        }
    }

    @Override
    public String getTestCaseElementName() {
        return "testcase";
    }
}

