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
package com.microfocus.bdd.ut;

import com.microfocus.bdd.api.*;
import com.microfocus.bdd.Bdd2Octane;
import com.microfocus.bdd.JunitReportReader;
import com.microfocus.bdd.PythonBehaveHandler;
import org.junit.Before;
import org.junit.Test;
import org.junit.Assert;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static com.microfocus.bdd.api.Status.FAILED;
import static com.microfocus.bdd.api.Status.PASSED;
import static com.microfocus.bdd.api.Status.SKIPPED;

public class TestPythonBehaveHandler {
    private static final String SAMPLE = "src/test/resources/python-behave/1.3.3/";
    private OctaneFeature octaneFeature;

    @Before
    public void setup() {
        octaneFeature = TestUtil.parseFeatureFile("src/test/resources/features/robustgherkin.feature");
    }

    @Test
    public void testFailedScenario() {
        PythonBehaveHandler handler = new PythonBehaveHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/python-behave/TESTS-python-behave-all-fail.xml",
                "testcase", 1);
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name", "Some determinable business situation",
                handler.getScenarioName(octaneFeature));
        Assert.assertEquals("handler can get back file path", "features/dealer.feature",
                handler.getFeatureFile().get());
    }

    @Test
    public void testExceptionScenario() {
        PythonBehaveHandler handler = new PythonBehaveHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/python-behave/TESTS-python-behave-exceptions.xml",
                "testcase", 1);
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name", "Some determinable business situation",
                handler.getScenarioName(octaneFeature));
        Assert.assertEquals("handler can get back file path", "features\\robustGherkin.feature",
                handler.getFeatureFile().get());
        OctaneStep errorStep = new OctaneStep("And", "some other action", null, null, null);
        handler.fillStep(errorStep);
        Assert.assertTrue("Handle recognize error status", errorStep.getStatus()==Status.FAILED);
    }

    @Test
    public void testPassSkipFailedScenario() {
        PythonBehaveHandler handler = new PythonBehaveHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/python-behave/TESTS-python-behave-pass-skip-fail.xml",
                "testcase", 1);
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name", "Some determinable business situation",
                handler.getScenarioName(octaneFeature));
        Assert.assertEquals("handler can get back file path", "features/dealer.feature",
                handler.getFeatureFile().get());
        OctaneStep skippedStep = new OctaneStep("Then", "some testable outcome is achieved", null, null, null);
        handler.fillStep(skippedStep);
        Assert.assertTrue("Handle recognize skipped status", skippedStep.getStatus()==Status.SKIPPED);
        
        OctaneStep failedStep = new OctaneStep( "Given", "the following people exist:", null, null, null);
        handler.fillStep(failedStep);
        Assert.assertTrue("Handle recognize failed status", failedStep.getStatus()==Status.FAILED);
    }

    @Test
    public void testPassedScenario() {
        PythonBehaveHandler handler = new PythonBehaveHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/python-behave/TESTS-python-behave-all-pass.xml",
                "testcase", 1);
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name", "Some determinable business situation",
                handler.getScenarioName(octaneFeature));
        Assert.assertFalse("handler can NOT get back file path", handler.getFeatureFile().isPresent());
    }

    @Test
    public void testOutlineScenario() {
        PythonBehaveHandler handler = new PythonBehaveHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/python-behave/TESTS-python-behave-all-pass.xml",
                "testcase", 3);
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        String scenarioName = handler.getScenarioName(octaneFeature);
        Assert.assertEquals("handler can get back scenario name", "feeding a cow <name> yum yum yum", scenarioName);
    }

    @Test
    public void testStepResultsAndDurations() {
        // "When another passing step ... passed in 0.250s"
        List<OctaneStep> steps = assertScenario(getHandler("basics", "All steps pass"), sampleFeature("basics"),
                "All steps pass", 0, PASSED, PASSED, PASSED, PASSED);
        Assert.assertEquals("the duration of an Octane step is in nanoseconds",
                Arrays.asList("0", "0", "250000000", "0"), steps.stream().map(step -> attribute(step, "duration")).collect(Collectors.toList()));
    }

    @Test
    public void testFailedSteps() {
        List<String> scenarios = Arrays.asList("Middle step fails", "Step raises an error", "Undefined step", "Pending step");
        List<String> messages = Arrays.asList("ASSERT FAILED: middle step failure", "TypeError: unexpected error",
                "When a step without any definition ... undefined", "StepNotImplementedError: a pending step");
        for (int i = 0; i < scenarios.size(); i++) {
            List<OctaneStep> steps = assertScenario(getHandler("basics", scenarios.get(i)), sampleFeature("basics"), scenarios.get(i), 0,
                    PASSED, PASSED, FAILED, SKIPPED);
            Assert.assertTrue(scenarios.get(i), stepXml(steps.get(2)).contains(messages.get(i)));
        }
    }

    @Test
    public void testSkippedScenario() {
        // the steps before the step that skipped the scenario passed
        assertScenario(getHandler("basics", "Skipped scenario"), sampleFeature("basics"), "Skipped scenario", 0,
                PASSED, PASSED, SKIPPED, SKIPPED);
    }

    @Test
    public void testRepeatedIdenticalSteps() throws IOException {
        assertScenario(getHandler("basics", "Repeated identical steps"), sampleFeature("basics"), "Repeated identical steps", 0,
                PASSED, PASSED, PASSED, FAILED, SKIPPED);
        // the steps are told apart by their order in system-out, not by the name of the failing step
        PythonBehaveHandler handler = getHandler(testcase("Repeated steps", "error",
                "Failing step: * a passing step ... failed in 0.000s\nLocation: features/a.feature:6\nASSERT FAILED: second",
                "Given a passing step ... passed in 0.000s", "* a passing step ... passed in 0.000s", "* a passing step ... failed in 0.000s"));
        assertScenario(handler, behaveFeature(), "Repeated steps", 0, PASSED, PASSED, FAILED);
    }

    @Test
    public void testScenarioHookFails() throws IOException {
        // the failure is reported on the first step that did not pass, or on the last step if all of them passed
        List<OctaneStep> steps = assertScenario(getHandler("hooks", "Before hook fails"), sampleFeature("hooks"), "Before hook fails", 0,
                FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(0)).contains("HOOK-ERROR in before_scenario: RuntimeError: before hook failure"));
        steps = assertScenario(getHandler("hooks", "After hook fails"), sampleFeature("hooks"), "After hook fails", 0,
                PASSED, FAILED);
        Assert.assertTrue(stepXml(steps.get(1)).contains("HOOK-ERROR in after_scenario: RuntimeError: after hook failure"));
        // a scenario that skipped itself, and then failed in its after_scenario hook
        PythonBehaveHandler handler = getHandler("<testcase classname=\"a.Behave cases\" name=\"Skipped in the middle\" status=\"hook_error\">"
                + "<error type=\"RuntimeError\" message=\"HOOK-ERROR in after_scenario: RuntimeError: after hook failure\">"
                + "<![CDATA[Traceback:\n  File \"features/environment.py\", line 8, in after_scenario]]></error><system-out><![CDATA[\n"
                + "@scenario.begin\n  Scenario: Skipped in the middle\n    Given a passing step ... passed in 0.000s\n"
                + "    When a step that skips the scenario ... skipped in 0.000s\n    Then a final passing step ... skipped in 0.000s\n\n"
                + "@scenario.end\n]]></system-out></testcase>");
        assertScenario(handler, behaveFeature(), "Skipped in the middle", 0, PASSED, FAILED, SKIPPED);
    }

    @Test
    public void testScenarioHookFailsWithoutScenarioText() {
        // -D behave.reporter.junit.show_scenarios=false: the report has no step result, the failure is reported on the first step
        PythonBehaveHandler handler = getHandler("<testcase classname=\"hooks.Latest hooks\" name=\"After hook fails\" status=\"hook_error\">"
                + "<error type=\"RuntimeError\" message=\"HOOK-ERROR in after_scenario: RuntimeError: after hook failure\">"
                + "<![CDATA[Traceback:\n  File \"features/environment.py\", line 8, in after_scenario]]></error><system-out><![CDATA[\n"
                + "Captured stdout:\nHOOK-ERROR in after_scenario: RuntimeError: after hook failure\n]]></system-out></testcase>");
        List<OctaneStep> steps = assertScenario(handler, sampleFeature("hooks"), "After hook fails", 0, FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(0)).contains("HOOK-ERROR in after_scenario: RuntimeError: after hook failure"));
    }

    @Test
    public void testStepHookFails() throws IOException {
        // the step of a failed before_step or after_step hook has the status hook_error
        PythonBehaveHandler handler = getHandler(testcase("Step hook fails", "error",
                "Failing step: Given a passing step ... hook_error in 0.000s\nLocation: features/a.feature:9\nRuntimeError: before step hook failure",
                "Given a passing step ... hook_error in 0.000s", "Then a final passing step ... skipped in 0.000s"));
        assertScenario(handler, behaveFeature(), "Step hook fails", 0, FAILED, SKIPPED);
    }

    @Test
    public void testScenarioHookFailsWithoutSteps() throws IOException {
        PythonBehaveHandler handler = getHandler(testcase("No steps", "error", null));
        try {
            handler.getScenarioName(behaveFeature());
            Assert.fail("the failure cannot be reported without steps");
        } catch (IllegalStateException e) {
            Assert.assertEquals("Scenario \"No steps\" failed outside its steps (HOOK-ERROR in before_scenario: RuntimeError: "
                    + "before hook failure), and has no step to report the failure", e.getMessage());
        }
    }

    @Test
    public void testUntestedSteps() throws IOException {
        // e.g. the steps of the scenarios of a feature whose before_feature hook failed, which the report does not record
        PythonBehaveHandler handler = getHandler(testcase("Step hook fails", null, null,
                "Given a passing step ... untested in 0.000s", "Then a final passing step ... untested in 0.000s"));
        assertScenario(handler, behaveFeature(), "Step hook fails", 0, SKIPPED, SKIPPED);
    }

    @Test
    public void testFailedStepWithoutFailure() throws IOException {
        PythonBehaveHandler handler = getHandler(testcase("Step hook fails", null, null,
                "Given a passing step ... failed in 0.000s", "Then a final passing step ... skipped in 0.000s"));
        List<OctaneStep> steps = assertScenario(handler, behaveFeature(), "Step hook fails", 0, FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(0)).contains("The step is failed"));
    }

    @Test
    public void testNameAndFeature() {
        PythonBehaveHandler handler = getHandler("basics", "Middle step fails");
        Assert.assertEquals("python-behave", handler.getName());
        Assert.assertEquals("testcase", handler.getTestCaseElementName());
        Assert.assertEquals("Latest basics", handler.getFeatureName().get());
        Assert.assertEquals("the Location of the failing step", "features/basics.feature", handler.getFeatureFile().get());
        Assert.assertFalse(getHandler("basics", "All steps pass").getFeatureFile().isPresent());
    }

    @Test
    public void testStepsWithoutTimings() throws IOException {
        // -D behave.reporter.junit.show_timings=false, and a line of the captured output after @scenario.end
        PythonBehaveHandler handler = getHandler(testcase("Step hook fails", null, null,
                "Given a passing step ... passed", "@scenario.end", "Captured stdout:", "Then a final passing step ... failed"));
        List<OctaneStep> steps = assertScenario(handler, behaveFeature(), "Step hook fails", 0, PASSED, PASSED);
        Assert.assertEquals("0", attribute(steps.get(0), "duration"));
    }

    @Test
    public void testOutlineRows() {
        OctaneFeature feature = sampleFeature("outlines");
        String outline = "Eating <eat> of <start> cucumbers";
        assertScenario(getHandler("outlines", "Eating 5 of 12 cucumbers -- @1.1 Few"), feature, outline, 1, PASSED, PASSED, PASSED, PASSED);
        assertScenario(getHandler("outlines", "Eating 5 of 20 cucumbers -- @1.2 Few"), feature, outline, 2, PASSED, PASSED, PASSED, FAILED);
        assertScenario(getHandler("outlines", "Eating 1 of 100 cucumbers -- @2.1 Many"), feature, outline, 3, PASSED, PASSED, PASSED, PASSED);
        assertScenario(getHandler("outlines", "Eating 5 of 12 cucumbers -- @2.2 Many"), feature, outline, 4, PASSED, PASSED, PASSED, FAILED);
        assertScenario(getHandler("outlines", "Counting cucumbers -- @1.1 "), feature, "Counting cucumbers", 1, PASSED, PASSED, PASSED);
    }

    @Test
    public void testOutlineRowsInRule() throws IOException {
        OctaneFeature feature = behaveFeature();
        String outline = "Outline in a rule <value>";
        Assert.assertEquals(3, outlineIndex(feature, outline, "Outline in a rule 3 -- @2.2 B"));
        // a row that is not in the Examples, or a name without the row: the rows are merged in the order of the report
        Assert.assertEquals(0, outlineIndex(feature, outline, "Outline in a rule 3 -- @3.1 C"));
        Assert.assertEquals(0, outlineIndex(feature, outline, "Outline in a rule 3"));
    }

    @Test
    public void testReportOfOneExamplesRow() throws Exception {
        // e.g. "behave --no-skipped features/outlines.feature:19" reports the last row of "Many" only
        String report = new String(Files.readAllBytes(Paths.get(SAMPLE + "reports/TESTS-outlines.xml")), StandardCharsets.UTF_8);
        int start = report.indexOf("<testcase classname=\"outlines.Latest outlines\" name=\"Eating 5 of 12 cucumbers -- @2.2 Many\"");
        String row = report.substring(start, report.indexOf("</testcase>", start) + "</testcase>".length());
        Path reportFile = Paths.get("target", "python-behave-one-examples-row.xml");
        Path resultFile = Paths.get("target", "python-behave-one-examples-row-result.xml");
        Files.write(reportFile, ("<testsuite name=\"outlines.Latest outlines\">" + row + "</testsuite>").getBytes(StandardCharsets.UTF_8));

        new Bdd2Octane(Collections.singletonList(reportFile.toString()),
                Collections.singletonList(SAMPLE + "features/outlines.feature"), resultFile.toString(), "python-behave").run();

        Document result = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(resultFile.toFile());
        NodeList scenarios = result.getElementsByTagName("scenario");
        Assert.assertEquals("only the reported row is in the result", 1, scenarios.getLength());
        org.w3c.dom.Element scenario = (org.w3c.dom.Element) scenarios.item(0);
        Assert.assertEquals("the row is matched by its number, not by its order", "4", scenario.getAttribute("outlineIndex"));
        NodeList steps = scenario.getElementsByTagName("step");
        Assert.assertEquals("Then I should have 8 cucumbers", ((org.w3c.dom.Element) steps.item(3)).getAttribute("name"));
        Assert.assertEquals("failed", ((org.w3c.dom.Element) steps.item(3)).getAttribute("status"));
    }

    private static OctaneFeature sampleFeature(String name) {
        return TestUtil.parseFeatureFile(SAMPLE + "features/" + name + ".feature");
    }

    private static OctaneFeature behaveFeature() throws IOException {
        Path featureFile = Paths.get("target", "python-behave-cases.feature");
        Files.write(featureFile, String.join("\n",
                "Feature: Behave cases",
                "",
                "  Scenario: Repeated steps",
                "    Given a passing step",
                "    * a passing step",
                "    * a passing step",
                "",
                "  Scenario: Step hook fails",
                "    Given a passing step",
                "    Then a final passing step",
                "",
                "  Scenario: Skipped in the middle",
                "    Given a passing step",
                "    When a step that skips the scenario",
                "    Then a final passing step",
                "",
                "  Scenario: No steps",
                "",
                "  Rule: A rule",
                "",
                "    Scenario Outline: Outline in a rule <value>",
                "      Given a passing step",
                "",
                "      Examples: A",
                "        | value |",
                "        | 1     |",
                "",
                "      Examples: B",
                "        | value |",
                "        | 2     |",
                "        | 3     |",
                "").getBytes(StandardCharsets.UTF_8));
        return TestUtil.parseFeatureFile(featureFile.toString());
    }

    // a testcase with the step lines of system-out, which failed if failureText is not null
    private static String testcase(String name, String failure, String failureText, String... steps) {
        String failureElement = failure == null ? "" : failureText == null
                ? "<error type=\"RuntimeError\" message=\"HOOK-ERROR in before_scenario: RuntimeError: before hook failure\">"
                + "<![CDATA[Traceback:\n  File \"features/environment.py\", line 3, in before_scenario]]></error>"
                : "<" + failure + " type=\"RuntimeError\" message=\"failure\"><![CDATA[\n" + failureText + "]]></" + failure + ">";
        return "<testcase classname=\"a.Behave cases\" name=\"" + name + "\" status=\"" + (failure == null ? "passed" : failure)
                + "\" time=\"0\">" + failureElement + "<system-out><![CDATA[\n@scenario.begin\n  Scenario: " + name + "\n    "
                + String.join("\n    ", steps) + (Arrays.asList(steps).contains("@scenario.end") ? "" : "\n\n@scenario.end")
                + "\n]]></system-out></testcase>";
    }

    private static PythonBehaveHandler getHandler(String testcaseXml) {
        try (JunitReportReader reader = new JunitReportReader(
                new ByteArrayInputStream(("<testsuite>" + testcaseXml + "</testsuite>").getBytes(StandardCharsets.UTF_8)), "testcase")) {
            PythonBehaveHandler handler = new PythonBehaveHandler();
            handler.setElement(reader.iterator().next());
            return handler;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }

    private static PythonBehaveHandler getHandler(String report, String testcaseName) {
        String reportFile = SAMPLE + "reports/TESTS-" + report + ".xml";
        try (JunitReportReader reader = new JunitReportReader(new FileInputStream(reportFile), "testcase")) {
            for (Element element : reader) {
                if (testcaseName.equals(element.getAttribute("name"))) {
                    PythonBehaveHandler handler = new PythonBehaveHandler();
                    handler.setElement(element);
                    return handler;
                }
            }
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalArgumentException("No testcase \"" + testcaseName + "\" in " + reportFile);
    }

    private static int outlineIndex(OctaneFeature feature, String outline, String testcaseName) {
        PythonBehaveHandler handler = getHandler(testcase(testcaseName, null, null, "Given a passing step ... passed in 0.000s"));
        Assert.assertEquals(outline, handler.getScenarioName(feature));
        return handler.getOutlineIndex().orElse(0);
    }

    // fills the steps as Bdd2Octane does: the steps after the first step that did not pass are skipped
    private static List<OctaneStep> assertScenario(PythonBehaveHandler handler, OctaneFeature feature, String scenarioName,
                                                   int outlineIndex, Status... statuses) {
        Assert.assertEquals("handler can get back scenario name", scenarioName, handler.getScenarioName(feature));
        Assert.assertEquals("handler can get back outline index", outlineIndex, handler.getOutlineIndex().orElse(0));
        List<OctaneStep> steps = feature.getScenarios(scenarioName).get(Math.max(outlineIndex - 1, 0)).getSteps();
        boolean stopped = false;
        for (OctaneStep step : steps) {
            if (stopped) {
                step.setStatus(SKIPPED);
            } else {
                handler.fillStep(step);
                stopped = step.getStatus() != PASSED;
            }
        }
        Assert.assertEquals("handler can get back step statuses", Arrays.asList(statuses),
                steps.stream().map(OctaneStep::getStatus).collect(Collectors.toList()));
        return steps;
    }

    private static String stepXml(OctaneStep step) {
        StringWriter xml = new StringWriter();
        try {
            XMLStreamWriter writer = XMLOutputFactory.newInstance().createXMLStreamWriter(xml);
            step.writeToXml(writer);
            writer.flush();
        } catch (XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        return xml.toString();
    }

    private static String attribute(OctaneStep step, String name) {
        String xml = stepXml(step);
        int start = xml.indexOf(name + "=\"") + name.length() + 2;
        return xml.substring(start, xml.indexOf('"', start));
    }

    // @Test
    // public void testTwoOutlineScenarioWithSameName() {
    // Element element = TestUtil.getXmlElement(
    // "src/test/resources/cucumber-jvm/3outlines/test_result_passed.xml",
    // "testcase",
    // 4);

    // CucumberJvmHandler handler = new CucumberJvmHandler();
    // handler.setElement(element);

    // Assert.assertEquals("handler can get back feature name",
    // "Some terse yet descriptive text of what is desired like bla bla 3 examples",
    // handler.getFeatureName().get());
    // String scenarioName = handler.getScenarioName(
    // TestUtil.parseFeatureFile("src/test/resources/features/robustgherkin_has_3_examples.feature"));
    // Assert.assertEquals("handler can get back scenario name",
    // "feeding a cow <name> yum yum yum", scenarioName);
    // }
}
