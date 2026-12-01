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

import com.microfocus.bdd.*;
import com.microfocus.bdd.api.*;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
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
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

import static com.microfocus.bdd.api.Status.FAILED;
import static com.microfocus.bdd.api.Status.PASSED;
import static com.microfocus.bdd.api.Status.SKIPPED;

public class TestCucumberJvmHandler {

    private OctaneFeature octaneFeature;

    @Before
    public void setup() {
        octaneFeature = TestUtil.parseFeatureFile("src/test/resources/features/robustgherkin.feature");
    }

    @Test
    public void testFailedScenario() {
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/surefire2.12.4/TEST-hellocucumber.failed.RunCucumberTest.xml", "testcase", 1);
        handler.setElement(element);
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla",
                handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "Some determinable business situation", handler.getScenarioName(octaneFeature));
        Assert.assertEquals("handler can get back file path",
                "file:///C:/junit2octane/src/test/resources/features/robustgherkin.feature",
                handler.getFeatureFile().get());
        OctaneStep step = new OctaneStep("Given", "the following people exist:", null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("Handle recognize passed status", step.getStatus()==Status.FAILED);
    }

    @Test
    public void testExceptionScenario() {
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/surefire2.12.4/TEST-hellocucumber.failed.RunCucumberTest.xml", "testcase", 2);
        handler.setElement(element);
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla",
                handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "Some another scenario 2", handler.getScenarioName(octaneFeature));
        Assert.assertEquals("handler can get back file path",
                "file:///C:/junit2octane/src/test/resources/features/robustgherkin.feature",
                handler.getFeatureFile().get());
        OctaneStep step = new OctaneStep("Given", "some precondition", null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("Handle recognize failed status", step.getStatus()==Status.FAILED);
    }

    @Test
    public void testRuntimeExceptionScenario() {
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/surefire2.12.4/TEST-hellocucumber.failed.RunCucumberTest.xml", "testcase", 4);
        handler.setElement(element);
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla",
                handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "feeding a cow <name> yum yum yum", handler.getScenarioName(octaneFeature));
        Assert.assertEquals("handler can get back file path",
                "file:///C:/junit2octane/src/test/resources/features/robustgherkin.feature",
                handler.getFeatureFile().get());
        OctaneStep step = new OctaneStep("Given", "the cow weighs 500 kg", null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("Handle recognize failed status", step.getStatus()==Status.FAILED);
    }


    @Test
    public void testPassedScenario(){
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/surefire2.12.4/TEST-hellocucumber.passed.RunCucumberTest.xml", "testcase", 1);
        handler.setElement(element);
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla",
                handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "Some determinable business situation", handler.getScenarioName(octaneFeature));
        Assert.assertFalse("handler can NOT get back file path",
                handler.getFeatureFile().isPresent());
        OctaneStep step = new OctaneStep(null, null, null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("Handle recognize passed status", step.getStatus()==Status.PASSED);
    }

    @Test
    public void testOutlineScenario() {
        Element element = TestUtil.getXmlElement(
                "src/test/resources/cucumber-jvm/surefire2.12.4/TEST-hellocucumber.passed.RunCucumberTest.xml",
                "testcase",
                3);

        CucumberJvmHandler handler = new CucumberJvmHandler();
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla",
                handler.getFeatureName().get());
        String scenarioName = handler.getScenarioName(octaneFeature);
        Assert.assertEquals("handler can get back scenario name",
                "feeding a cow <name> yum yum yum", scenarioName);
    }

    @Test
    public void testTwoOutlineScenarioWithSameName() {
        Element element = TestUtil.getXmlElement(
                "src/test/resources/cucumber-jvm/3outlines/test_result_passed.xml",
                "testcase",
                4);

        CucumberJvmHandler handler = new CucumberJvmHandler();
        handler.setElement(element);

        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla 3 examples",
                handler.getFeatureName().get());
        String scenarioName = handler.getScenarioName(
                TestUtil.parseFeatureFile("src/test/resources/features/robustgherkin_has_3_examples.feature"));
        Assert.assertEquals("handler can get back scenario name",
                "feeding a cow <name> yum yum yum", scenarioName);
    }

    @Test
    public void testSkippedScenario() throws XMLStreamException {
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Iterator<Element> element = new JunitReportReader(new ByteArrayInputStream(
                ("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n" +
                "<testsuite errors=\"0\" failures=\"0\" name=\"io.cucumber.core.plugin.JUnitFormatter\" skipped=\"0\" tests=\"4\" time=\"0.206\">\n" +
                "    <testcase classname=\"Some terse yet descriptive text of what is desired like bla bla\" name=\"Some determinable business situation\" time=\"0.027\">\n" +
                "        <skipped>\n" +
                "        </skipped>\n" +
                "    </testcase>\n" +
                " </testsuite>").getBytes(StandardCharsets.UTF_8)), "testcase").iterator();
        handler.setElement(element.next());
        OctaneStep step = new OctaneStep(null, null, null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("handler can recognize skipped status", step.getStatus()==Status.SKIPPED);
    }

    @Test
    public void testGetFeatureFilePath() {
        Element element = TestUtil.getXmlElement(
                "src/test/resources/cucumber-jvm/calculatortwo.xml",
                "testcase",
                4);

        CucumberJvmHandler handler = new CucumberJvmHandler();
        handler.setElement(element);

        Assert.assertEquals("handler can get back file path",
                "file:src/test/resources/features/addtwo/calculator.feature",
                handler.getFeatureFile().get());
    }

    @Test
    public void testStrictModeWithUndefinedMethod(){
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/strict-mode/strict-mode.xml",
                "testcase", 3);
        handler.setElement(element);
        Assert.assertEquals("handler can get back feature name",
                "Validate manual Bike lookup API in Guidewire Customer Engage 10",
                handler.getFeatureName().get());
        Assert.assertFalse("handler can NOT get back file path",
                handler.getFeatureFile().isPresent());
        OctaneStep step = new OctaneStep("And", "nothing happened", null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("Handle recognize failed status", step.getStatus()==Status.FAILED);
    }

    @Test
    public void testSurefire221PrettyMode(){
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/surefire2.22.1/TEST-hellocucumber.failed.RunCucumberTest.xml",
                "testcase", 3);
        handler.setElement(element);
        Assert.assertTrue("handler can get back file path",
                handler.getFeatureFile().isPresent());
        OctaneStep step = new OctaneStep("When", "we calculate the feeding requirements", null, null, null);
        handler.fillStep(step);
        Assert.assertTrue("Handle recognize failed status", step.getStatus()==Status.FAILED);
    }

    @Test
    public void testSurefireEmptyFeatureName(){
        CucumberJvmHandler handler = new CucumberJvmHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/empty-feature-name/TEST-empty-feature-name.xml",
                "testcase", 3);
        handler.setElement(element);
        Assert.assertTrue("handler doesn't return feature name",
                !handler.getFeatureName().isPresent());
    }

    // reports of Cucumber-JVM 8.1.0: of the junit plugin, and of Surefire 3.6.1 with JUnit 5 and with JUnit 4
    private static final String SAMPLE = "src/test/resources/cucumber-jvm/8.1.0/";
    private static final String JUNIT_PLUGIN = "reports/cucumber.xml";
    private static final String SUREFIRE_JUNIT5 = "reports/surefire-junit5/TEST-sample.RunCucumberTest.xml";
    private static final String SUREFIRE_JUNIT4 = "reports/surefire-junit4/TEST-sample.RunCucumberTest.xml";

    @Test
    public void testJunitPluginStepResults() {
        // the status of each step is in system-out
        assertScenario(getHandler(JUNIT_PLUGIN, "All steps pass"), "basics", "All steps pass", 0, PASSED, PASSED, PASSED, PASSED);
        for (String scenario : Arrays.asList("Middle step fails", "Step raises an error", "Pending step", "Ambiguous step")) {
            assertScenario(getHandler(JUNIT_PLUGIN, scenario), "basics", scenario, 0, PASSED, PASSED, FAILED, SKIPPED);
        }
        List<OctaneStep> steps = assertScenario(getHandler(JUNIT_PLUGIN, "Undefined step"), "basics", "Undefined step", 0,
                PASSED, PASSED, FAILED, SKIPPED);
        Assert.assertTrue("an empty failure is replaced with the step status", stepXml(steps.get(2)).contains("The step is undefined"));
        assertScenario(getHandler(JUNIT_PLUGIN, "Skipped scenario"), "basics", "Skipped scenario", 0, PASSED, PASSED, SKIPPED, SKIPPED);
        assertScenario(getHandler(JUNIT_PLUGIN, "Repeated identical steps"), "basics", "Repeated identical steps", 0,
                PASSED, PASSED, PASSED, FAILED, SKIPPED);
        assertScenario(getHandler(JUNIT_PLUGIN, "First rule - Rule scenario fails"), "rules", "Rule scenario fails", 0,
                PASSED, PASSED, PASSED, FAILED);
    }

    @Test
    public void testSurefireStepResults() {
        // the failed step is read from the failure
        for (String report : Arrays.asList(SUREFIRE_JUNIT5, SUREFIRE_JUNIT4)) {
            String feature = report.equals(SUREFIRE_JUNIT5) ? "Latest basics - " : "";
            assertScenario(getHandler(report, feature + "All steps pass"), "basics", "All steps pass", 0, PASSED, PASSED, PASSED, PASSED);
            for (String scenario : Arrays.asList("Middle step fails", "Step raises an error", "Undefined step", "Pending step", "Ambiguous step")) {
                List<OctaneStep> steps = assertScenario(getHandler(report, feature + scenario), "basics", scenario, 0,
                        PASSED, PASSED, FAILED, SKIPPED);
                Assert.assertFalse(scenario, stepXml(steps.get(2)).contains("SYSTEM-ERRORS"));
            }
            assertScenario(getHandler(report, feature + "Skipped scenario"), "basics", "Skipped scenario", 0,
                    SKIPPED, SKIPPED, SKIPPED, SKIPPED);
            // the failed step is found by its name: the first of the identical steps is reported as failed
            assertScenario(getHandler(report, feature + "Repeated identical steps"), "basics", "Repeated identical steps", 0,
                    PASSED, PASSED, FAILED, SKIPPED, SKIPPED);
        }
        assertScenario(getHandler(SUREFIRE_JUNIT5, "Latest rules - First rule - Rule scenario fails"), "rules", "Rule scenario fails", 0,
                PASSED, PASSED, PASSED, FAILED);
        assertScenario(getHandler(SUREFIRE_JUNIT4, "Rule scenario fails"), "rules", "Rule scenario fails", 0,
                PASSED, PASSED, PASSED, FAILED);
    }

    @Test
    public void testUndefinedStepWithParameter() {
        // the snippet of the undefined step has the parameter "{int}", the message has the text of the step
        CucumberJvmHandler handler = getHandler("<testcase name=\"Latest outlines - Eating &lt;eat&gt; of &lt;start&gt; cucumbers - Few - "
                + "Example #1.1: Eating 5 of 12 cucumbers\" classname=\"RunCucumberTest\"><error message=\"The step &apos;there are 12 "
                + "cucumbers&apos; is undefined.&#10;You can implement this step using the snippet(s) below:&#10;&#10;@Given(&quot;there are "
                + "{int} cucumbers&quot;)&#10;public void there_are_cucumbers(Integer int1) {&#10;}&#10;\" "
                + "type=\"io.cucumber.junit.platform.engine.UndefinedStepException\"></error></testcase>");
        assertScenario(handler, "outlines", "Eating <eat> of <start> cucumbers", 1, PASSED, FAILED, SKIPPED, SKIPPED);
    }

    @Test
    public void testFailedStepNotInScenario() {
        // e.g. the feature file changed after the run: the failed scenario is reported as skipped, never as passed
        assertScenario(getHandler("<testcase classname=\"RunCucumberTest\" name=\"Latest basics - Middle step fails\">"
                + "<failure message=\"middle step failure\" type=\"java.lang.AssertionError\"><![CDATA[java.lang.AssertionError: middle step failure\n"
                + "\tat \u273D.a renamed step(classpath:features/basics.feature:14)\n]]></failure></testcase>"),
                "basics", "Middle step fails", 0, SKIPPED, SKIPPED, SKIPPED, SKIPPED);
        // the failed step is a step of another Examples row
        assertScenario(getHandler("<testcase name=\"Latest outlines - Eating &lt;eat&gt; of &lt;start&gt; cucumbers - Few - Example #1.1: "
                + "Eating 5 of 12 cucumbers\" classname=\"RunCucumberTest\"><failure message=\"15 != 14\" type=\"java.lang.AssertionError\">"
                + "<![CDATA[java.lang.AssertionError: 15 != 14\n\tat \u273D.I should have 14 cucumbers(classpath:features/outlines.feature:9)\n]]>"
                + "</failure></testcase>"), "outlines", "Eating <eat> of <start> cucumbers", 1, SKIPPED, SKIPPED, SKIPPED, SKIPPED);
    }

    @Test
    public void testSurefireFeature() {
        // Surefire 3.6.1 writes the class of the runner as classname
        CucumberJvmHandler junit5 = getHandler(SUREFIRE_JUNIT5, "Latest basics - All steps pass");
        Assert.assertFalse(junit5.getFeatureFile().isPresent());
        Assert.assertEquals("the long naming strategy of JUnit 5 starts the name with the feature name",
                "Latest basics", junit5.getFeatureName(locator()).get());
        CucumberJvmHandler junit4 = getHandler(SUREFIRE_JUNIT4, "All steps pass");
        Assert.assertEquals("the pretty plugin of JUnit 4 writes the location of the scenario to system-out",
                "classpath:features/basics.feature", junit4.getFeatureFile().get());
    }

    @Test
    public void testPrettyLocationOfAFeatureClassname() {
        // older Surefire versions write the feature name as classname, which tells the feature
        Element element = TestUtil.getXmlElement("src/test/resources/cucumber-jvm/3outlines/junit5_scenario_outline1.xml", "testcase", 1);
        CucumberJvmHandler handler = new CucumberJvmHandler();
        handler.setElement(element);
        Assert.assertTrue(element.getChild("system-out").get().getText().contains("# com/mytest/twoscenarios/TwoSameOutlinedScenario.feature:"));
        Assert.assertFalse("the location in system-out is not used", handler.getFeatureFile().isPresent());
    }

    @Test
    public void testOutlineRows() {
        // by the numbers in the name of the junit plugin and of JUnit 5, by the line of the row in the pretty output of JUnit 4
        String outline = "Eating <eat> of <start> cucumbers";
        List<String[]> reports = Arrays.asList(
                new String[]{JUNIT_PLUGIN, outline + " - Few - #1.2: Eating 5 of 20 cucumbers", outline + " - Many - #2.2: Eating 5 of 12 cucumbers"},
                new String[]{SUREFIRE_JUNIT5, "Latest outlines - " + outline + " - Few - Example #1.2: Eating 5 of 20 cucumbers",
                        "Latest outlines - " + outline + " - Many - Example #2.2: Eating 5 of 12 cucumbers"},
                new String[]{SUREFIRE_JUNIT4, "Eating 5 of 20 cucumbers", "Eating 5 of 12 cucumbers #2"});
        for (String[] report : reports) {
            assertScenario(getHandler(report[0], report[1]), "outlines", outline, 2, PASSED, PASSED, PASSED, FAILED);
            assertScenario(getHandler(report[0], report[2]), "outlines", outline, 4, PASSED, PASSED, PASSED, FAILED);
        }
        // the rows 1 and 4 have the same values
        assertScenario(getHandler(SUREFIRE_JUNIT4, "Eating 5 of 12 cucumbers #1"), "outlines", outline, 1, PASSED, PASSED, PASSED, PASSED);
        assertScenario(getHandler(JUNIT_PLUGIN, "Counting cucumbers - #1.1"), "outlines", "Counting cucumbers", 1, PASSED, PASSED, PASSED);
        assertScenario(getHandler(SUREFIRE_JUNIT5, "Latest outlines - Counting cucumbers - Examples - Example #1.1"), "outlines",
                "Counting cucumbers", 1, PASSED, PASSED, PASSED);
        assertScenario(getHandler(SUREFIRE_JUNIT4, "Counting cucumbers"), "outlines", "Counting cucumbers", 1, PASSED, PASSED, PASSED);
    }

    @Test
    public void testFailureMessageAttribute() {
        // the message attribute is used when the failure has no text
        CucumberJvmHandler handler = getHandler("<testcase classname=\"Latest basics\" name=\"Middle step fails\">"
                + "<failure type=\"java.lang.AssertionError\" message=\"middle step failure\"/><system-out><![CDATA[\n"
                + stepResult("Given the background is ready", "passed") + stepResult("Given a passing step", "passed")
                + stepResult("When a step that fails with \"middle step failure\"", "failed") + stepResult("Then a final passing step", "skipped")
                + "]]></system-out></testcase>");
        List<OctaneStep> steps = assertScenario(handler, "basics", "Middle step fails", 0, PASSED, PASSED, FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(2)).contains("<![CDATA[middle step failure]]>"));
    }

    @Test
    public void testStepResultOfAnotherStep() {
        // e.g. the feature file changed after the run: the step that is not in the report is skipped
        CucumberJvmHandler handler = getHandler("<testcase classname=\"Latest basics\" name=\"Middle step fails\">"
                + "<failure type=\"java.lang.AssertionError\" message=\"middle step failure\"/><system-out><![CDATA[\n"
                + stepResult("Given the background is ready", "passed") + stepResult("Given another step", "passed")
                + stepResult("When a step that fails with \"middle step failure\"", "failed") + stepResult("Then a final passing step", "skipped")
                + "]]></system-out></testcase>");
        assertScenario(handler, "basics", "Middle step fails", 0, PASSED, SKIPPED, SKIPPED, SKIPPED);
    }

    @Test
    public void testUnknownStepResult() {
        CucumberJvmHandler handler = getHandler("<testcase classname=\"Latest basics\" name=\"Skipped scenario\"><skipped/><system-out><![CDATA[\n"
                + stepResult("Given the background is ready", "passed") + stepResult("Given a passing step", "passed")
                + stepResult("When a step that skips the scenario", "unknown") + stepResult("Then a final passing step", "unknown")
                + "]]></system-out></testcase>");
        assertScenario(handler, "basics", "Skipped scenario", 0, PASSED, PASSED, SKIPPED, SKIPPED);
    }

    @Test
    public void testRowNotInExamples() {
        // e.g. the feature file changed after the run: the rows are matched in the order of the report
        OctaneFeature outlines = TestUtil.parseFeatureFile(SAMPLE + "features/outlines.feature");
        CucumberJvmHandler junitPlugin = getHandler("<testcase classname=\"Latest outlines\" "
                + "name=\"Eating &lt;eat&gt; of &lt;start&gt; cucumbers - Many - #9.9: Eating 5 of 12 cucumbers\"/>");
        Assert.assertEquals("Eating <eat> of <start> cucumbers", junitPlugin.getScenarioName(outlines, locator()));
        Assert.assertFalse(junitPlugin.getOutlineIndex().isPresent());
        CucumberJvmHandler junit4 = getHandler("<testcase name=\"Eating 5 of 12 cucumbers #2\" classname=\"sample.RunCucumberTest\">"
                + "<system-out><![CDATA[\nScenario Outline: Eating 5 of 12 cucumbers # classpath:features/outlines.feature:99\n]]></system-out></testcase>");
        Assert.assertEquals("Eating <eat> of <start> cucumbers", junit4.getScenarioName(outlines, locator()));
        Assert.assertFalse(junit4.getOutlineIndex().isPresent());
    }

    @Test
    public void testFeatureNameWithDash() throws IOException {
        // the feature "Verify - with dash" of JUnit 5, not the feature "Verify"
        OctaneFeature feature = writeFeature("verify_rule_outline.feature", "Feature: Verify - with dash", "", "  Background:",
                "    Given the background is ready", "", "  Rule: A rule", "    Background:", "      Given a rule background step", "",
                "    Scenario Outline: Outline in a rule <value>", "      Given the value \"<value>\" is accepted", "", "      Examples:",
                "        | value   |", "        | x       |", "        | a (b) c |");
        writeFeature("verify.feature", "Feature: Verify", "", "  Scenario: Another scenario", "    Given a passing step");
        OctaneFeatureLocator locator = new OctaneFeatureLocator(Arrays.asList("target/cucumber-jvm/verify.feature", feature.getFeatureFile()));
        CucumberJvmHandler handler = getHandler("<testcase name=\"Verify - with dash - A rule - Outline in a rule &lt;value&gt; - Examples - "
                + "Example #1.2: Outline in a rule a (b) c\" classname=\"RunCucumberTest\" time=\"0.001\">\n    <failure message=\"value a (b) c\" "
                + "type=\"java.lang.AssertionError\"><![CDATA[java.lang.AssertionError: value a (b) c\n"
                + "\tat sample.StepDefinitions.theValueIsAccepted(StepDefinitions.java:106)\n"
                + "\tat \u273D.the value \"a (b) c\" is accepted(classpath:features/verify_rule_outline.feature:11)\n]]></failure>\n  </testcase>");
        Assert.assertEquals("Verify - with dash", handler.getFeatureName(locator).get());
        assertScenario(handler, feature, locator, "Outline in a rule <value>", 2, PASSED, PASSED, FAILED);
    }

    @Test
    public void testRowsWithSpecialValues() throws IOException {
        // the names of JUnit 4 have the values of the rows, the pretty output has the lines of the rows
        OctaneFeature feature = writeFeature("verify_values.feature", "Feature: Verify values", "", "  Scenario Outline: Special <value>",
                "    Given the value \"<value>\" is accepted", "", "    Examples:", "      | value   |", "      | a \\| b  |", "      |         |",
                "      | \u00fcn\u00ef     |", "      | a (b) c |", "      | 1       |", "      | 1       |");
        OctaneFeatureLocator locator = new OctaneFeatureLocator(Collections.singletonList(feature.getFeatureFile()));
        String stepDefinition = "&amp#27;[39m &amp#27;[90m# sample.StepDefinitions.theValueIsAccepted(java.lang.String)&amp#27;[39m\n";
        assertScenario(getHandler("<testcase name=\"Special \" classname=\"sample.RunCucumberTest\" time=\"0.001\">\n    <system-out><![CDATA[\n"
                + "&amp#27;[1mScenario Outline:&amp#27;[22m Special          &amp#27;[90m# classpath:features/verify_values.feature:9&amp#27;[39m\n"
                + "  &amp#27;[32m\u2714&amp#27;[39m &amp#27;[32m&amp#27;[1mGiven &amp#27;[22mthe value &amp#27;[1m\"\"&amp#27;[22m is accepted" + stepDefinition
                + "]]></system-out>\n  </testcase>"),
                feature, locator, "Special <value>", 2, PASSED);
        assertScenario(getHandler("<testcase name=\"Special a (b) c\" classname=\"sample.RunCucumberTest\" time=\"0.003\">\n"
                + "    <failure message=\"value a (b) c\" type=\"java.lang.AssertionError\"><![CDATA[java.lang.AssertionError: value a (b) c\n"
                + "\tat sample.StepDefinitions.theValueIsAccepted(StepDefinitions.java:106)\n"
                + "\tat \u273D.the value \"a (b) c\" is accepted(classpath:features/verify_values.feature:4)\n]]></failure>\n    <system-out><![CDATA[\n"
                + "&amp#27;[1mScenario Outline:&amp#27;[22m Special a (b) c         &amp#27;[90m# classpath:features/verify_values.feature:11&amp#27;[39m\n"
                + "  &amp#27;[31m\u2718&amp#27;[39m &amp#27;[31m&amp#27;[1mGiven &amp#27;[22mthe value &amp#27;[1m\"a (b) c\"&amp#27;[22m is accepted" + stepDefinition
                + "        &amp#27;[31mjava.lang.AssertionError: value a (b) c&amp#27;[39m\n"
                + "        &amp#27;[31m\tat sample.StepDefinitions.theValueIsAccepted(StepDefinitions.java:106)&amp#27;[39m\n"
                + "        &amp#27;[31m\tat \u273D.the value \"a (b) c\" is accepted(classpath:features/verify_values.feature:4)&amp#27;[39m\n"
                + "]]></system-out>\n  </testcase>"),
                feature, locator, "Special <value>", 4, FAILED);
        assertScenario(getHandler("<testcase name=\"Special 1 #2\" classname=\"sample.RunCucumberTest\" time=\"0.002\">\n    <system-out><![CDATA[\n"
                + "&amp#27;[1mScenario Outline:&amp#27;[22m Special 1         &amp#27;[90m# classpath:features/verify_values.feature:13&amp#27;[39m\n"
                + "  &amp#27;[32m\u2714&amp#27;[39m &amp#27;[32m&amp#27;[1mGiven &amp#27;[22mthe value &amp#27;[1m\"1\"&amp#27;[22m is accepted" + stepDefinition
                + "]]></system-out>\n  </testcase>"),
                feature, locator, "Special <value>", 6, PASSED);
    }

    @Test
    public void testNamesWithParentheses() throws IOException {
        // the names of the feature and of the rule are not regular expressions
        OctaneFeature feature = writeFeature("verify_special_names.feature", "Feature: Verify (special) names [x]", "",
                "  Scenario: Plain scenario (a)", "    Given a passing step", "", "  Scenario Outline: Outline (c) <value>",
                "    Given the value \"<value>\" is accepted", "", "    Examples: Values (d)", "      | value   |", "      | x       |",
                "      | a (b) c |", "", "  Rule: A rule (with parentheses)", "", "    Scenario: Rule scenario (b)", "      Given a passing step",
                "      Then the value \"a (b) c\" is accepted");
        OctaneFeatureLocator locator = new OctaneFeatureLocator(Collections.singletonList(feature.getFeatureFile()));
        String stackTrace = "<![CDATA[java.lang.AssertionError: value a (b) c\n\tat sample.StepDefinitions.theValueIsAccepted(StepDefinitions.java:106)\n"
                + "\tat \u273D.the value \"a (b) c\" is accepted(classpath:features/verify_special_names.feature:";
        // the junit plugin report
        assertScenario(getHandler("<testcase classname=\"Verify (special) names [x]\" name=\"A rule (with parentheses) - Rule scenario (b)\" time=\"0.0\">\n"
                + "<failure type=\"java.lang.AssertionError\" message=\"value a (b) c\">\n" + stackTrace + "18)\n]]>\n</failure>\n<system-out><![CDATA[\n"
                + "Given a passing step........................................................passed\n"
                + "Then the value \"a (b) c\" is accepted........................................failed\n]]></system-out>\n</testcase>"),
                feature, locator, "Rule scenario (b)", 0, PASSED, FAILED);
        // the Surefire report of JUnit 5
        assertScenario(getHandler("<testcase name=\"Verify (special) names [x] - Plain scenario (a)\" classname=\"RunCucumberTest\" time=\"0.061\"/>"),
                feature, locator, "Plain scenario (a)", 0, PASSED);
        assertScenario(getHandler("<testcase name=\"Verify (special) names [x] - Outline (c) &lt;value&gt; - Values (d) - Example #1.2: "
                + "Outline (c) a (b) c\" classname=\"RunCucumberTest\" time=\"0.006\">\n    <failure message=\"value a (b) c\" "
                + "type=\"java.lang.AssertionError\">" + stackTrace + "7)\n]]></failure>\n  </testcase>"),
                feature, locator, "Outline (c) <value>", 2, FAILED);
        assertScenario(getHandler("<testcase name=\"Verify (special) names [x] - A rule (with parentheses) - Rule scenario (b)\" "
                + "classname=\"RunCucumberTest\" time=\"0.002\">\n    <failure message=\"value a (b) c\" type=\"java.lang.AssertionError\">"
                + stackTrace + "18)\n]]></failure>\n  </testcase>"),
                feature, locator, "Rule scenario (b)", 0, PASSED, FAILED);
    }

    @Test
    public void testReportOfOneExamplesRow() throws Exception {
        // e.g. a rerun of the last row of "Many"
        assertReportOfOneExamplesRow(JUNIT_PLUGIN, "Eating &lt;eat&gt; of &lt;start&gt; cucumbers - Many - #2.2: Eating 5 of 12 cucumbers");
        assertReportOfOneExamplesRow(SUREFIRE_JUNIT5,
                "Latest outlines - Eating &lt;eat&gt; of &lt;start&gt; cucumbers - Many - Example #2.2: Eating 5 of 12 cucumbers");
        assertReportOfOneExamplesRow(SUREFIRE_JUNIT4, "Eating 5 of 12 cucumbers #2");
    }

    @Test
    public void testFailureOutsideSteps() throws IOException {
        // e.g. a hook failed: the steps are reported as skipped, a failed scenario is never reported as passed
        OctaneFeature hooks = writeFeature("hooks.feature", "Feature: Latest hooks", "",
                "  @failing-before-hook", "  Scenario: Before hook fails", "    Given a passing step", "    Then a final passing step", "",
                "  @failing-after-hook", "  Scenario: After hook fails", "    Given a passing step", "    Then a final passing step");
        OctaneFeatureLocator locator = new OctaneFeatureLocator(Collections.singletonList(hooks.getFeatureFile()));
        // the junit plugin report: the steps of a failed Before hook were skipped, the steps of a failed After hook passed
        assertScenario(getHandler("<testcase classname=\"Latest hooks\" name=\"Before hook fails\" time=\"0.0\">\n"
                + "<failure type=\"java.lang.IllegalStateException\" message=\"before hook failure\">\n<![CDATA[java.lang.IllegalStateException: before hook failure\n"
                + "\tat sample.StepDefinitions.failingBeforeHook(StepDefinitions.java:18)\n]]>\n</failure>\n<system-out><![CDATA[\n"
                + "Given a passing step........................................................skipped\n"
                + "Then a final passing step...................................................skipped\n]]></system-out>\n</testcase>"),
                hooks, locator, "Before hook fails", 0, SKIPPED, SKIPPED);
        assertScenario(getHandler("<testcase classname=\"Latest hooks\" name=\"After hook fails\" time=\"0.0\">\n"
                + "<failure type=\"java.lang.IllegalStateException\" message=\"after hook failure\">\n<![CDATA[java.lang.IllegalStateException: after hook failure\n"
                + "\tat sample.StepDefinitions.failingAfterHook(StepDefinitions.java:23)\n]]>\n</failure>\n<system-out><![CDATA[\n"
                + "Given a passing step........................................................passed\n"
                + "Then a final passing step...................................................passed\n]]></system-out>\n</testcase>"),
                hooks, locator, "After hook fails", 0, SKIPPED, SKIPPED);
        // the Surefire reports have no step results
        assertScenario(getHandler("<testcase name=\"Latest hooks - After hook fails\" classname=\"RunCucumberTest\" time=\"0.002\">\n"
                + "    <error message=\"after hook failure\" type=\"java.lang.IllegalStateException\"><![CDATA[java.lang.IllegalStateException: after hook failure\n"
                + "\tat sample.StepDefinitions.failingAfterHook(StepDefinitions.java:23)\n]]></error>\n  </testcase>"),
                hooks, locator, "After hook fails", 0, SKIPPED, SKIPPED);
        assertScenario(getHandler("<testcase name=\"After hook fails\" classname=\"sample.RunCucumberTest\" time=\"0.004\">\n"
                + "    <error message=\"after hook failure\" type=\"java.lang.IllegalStateException\"><![CDATA[java.lang.IllegalStateException: after hook failure\n"
                + "\tat sample.StepDefinitions.failingAfterHook(StepDefinitions.java:23)\n]]></error>\n    <system-out><![CDATA[\n@failing-after-hook\n"
                + "&amp#27;[1mScenario:&amp#27;[22m After hook fails    &amp#27;[90m# classpath:features/hooks.feature:9&amp#27;[39m\n"
                + "  &amp#27;[32m\u2714&amp#27;[39m &amp#27;[32m&amp#27;[1mGiven &amp#27;[22ma passing step&amp#27;[39m      &amp#27;[90m# sample.StepDefinitions.aPassingStep()&amp#27;[39m\n"
                + "  &amp#27;[32m\u2714&amp#27;[39m &amp#27;[32m&amp#27;[1mThen &amp#27;[22ma final passing step&amp#27;[39m &amp#27;[90m# sample.StepDefinitions.aPassingStep()&amp#27;[39m\n"
                + "        &amp#27;[31mjava.lang.IllegalStateException: after hook failure&amp#27;[39m\n"
                + "        &amp#27;[31m\tat sample.StepDefinitions.failingAfterHook(StepDefinitions.java:23)&amp#27;[39m\n"
                + "]]></system-out>\n  </testcase>"),
                hooks, locator, "After hook fails", 0, SKIPPED, SKIPPED);
    }

    @Test
    public void testTrimmedStackTrace() {
        // with the trimStackTrace option of Surefire the failure has only its first line, the location of the failed step is lost
        assertScenario(getHandler("<testcase name=\"Latest basics - Middle step fails\" classname=\"RunCucumberTest\" time=\"0.019\">\n"
                + "    <failure message=\"middle step failure\" type=\"java.lang.AssertionError\"><![CDATA[java.lang.AssertionError: middle step failure\n"
                + "]]></failure>\n  </testcase>"),
                "basics", "Middle step fails", 0, SKIPPED, SKIPPED, SKIPPED, SKIPPED);
        // the pretty output of JUnit 4 has no location of a pending step
        assertScenario(getHandler("<testcase name=\"Pending step\" classname=\"sample.RunCucumberTest\" time=\"0.005\">\n"
                + "    <error message=\"TODO: implement me\" type=\"io.cucumber.java.PendingException\"><![CDATA[io.cucumber.java.PendingException: "
                + "TODO: implement me\n]]></error>\n    <system-out><![CDATA[\n@BSPID2001REV0.1.0\n"
                + "&amp#27;[1mScenario:&amp#27;[22m Pending step            &amp#27;[90m# classpath:features/basics.feature:27&amp#27;[39m\n"
                + "  &amp#27;[32m\u2714&amp#27;[39m &amp#27;[32m&amp#27;[1mGiven &amp#27;[22mthe background is ready&amp#27;[39m "
                + "&amp#27;[90m# sample.StepDefinitions.theBackgroundIsReady()&amp#27;[39m\n"
                + "  &amp#27;[32m\u2714&amp#27;[39m &amp#27;[32m&amp#27;[1mGiven &amp#27;[22ma passing step&amp#27;[39m          "
                + "&amp#27;[90m# sample.StepDefinitions.aPassingStep()&amp#27;[39m\n"
                + "  &amp#27;[36m\u25A0&amp#27;[39m &amp#27;[36m&amp#27;[1mWhen &amp#27;[22ma pending step&amp#27;[39m           "
                + "&amp#27;[90m# sample.StepDefinitions.aPendingStep()&amp#27;[39m\n"
                + "        &amp#27;[36mTODO: implement me&amp#27;[39m\n"
                + "  &amp#27;[33m\u21B7&amp#27;[39m &amp#27;[33m&amp#27;[1mThen &amp#27;[22ma final passing step&amp#27;[39m     "
                + "&amp#27;[90m# sample.StepDefinitions.aPassingStep()&amp#27;[39m\n"
                + "]]></system-out>\n  </testcase>"),
                "basics", "Pending step", 0, SKIPPED, SKIPPED, SKIPPED, SKIPPED);
    }

    private static void assertReportOfOneExamplesRow(String report, String testcaseName) throws Exception {
        String xml = new String(Files.readAllBytes(Paths.get(SAMPLE + report)), StandardCharsets.UTF_8);
        int start = xml.lastIndexOf("<testcase", xml.indexOf("name=\"" + testcaseName + "\""));
        String row = xml.substring(start, xml.indexOf("</testcase>", start) + "</testcase>".length());
        Path reportFile = Paths.get("target", "cucumber-jvm-one-examples-row.xml");
        Path resultFile = Paths.get("target", "cucumber-jvm-one-examples-row-result.xml");
        Files.write(reportFile, ("<testsuite name=\"one row\">" + row + "</testsuite>").getBytes(StandardCharsets.UTF_8));

        new Bdd2Octane(Collections.singletonList(reportFile.toString()), Collections.singletonList(SAMPLE + "features/outlines.feature"),
                resultFile.toString(), "cucumber-jvm").run();

        Document result = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(resultFile.toFile());
        NodeList scenarios = result.getElementsByTagName("scenario");
        Assert.assertEquals(report + ": only the reported row is in the result", 1, scenarios.getLength());
        org.w3c.dom.Element scenario = (org.w3c.dom.Element) scenarios.item(0);
        Assert.assertEquals(report + ": the row is not matched by its order", "4", scenario.getAttribute("outlineIndex"));
        org.w3c.dom.Element failedStep = (org.w3c.dom.Element) scenario.getElementsByTagName("step").item(3);
        Assert.assertEquals("Then I should have 8 cucumbers", failedStep.getAttribute("name"));
        Assert.assertEquals("failed", failedStep.getAttribute("status"));
    }

    private static OctaneFeatureLocator locator() {
        return new OctaneFeatureLocator(Arrays.asList(SAMPLE + "features/basics.feature", SAMPLE + "features/outlines.feature",
                SAMPLE + "features/rules.feature"));
    }

    private static CucumberJvmHandler getHandler(String report, String testcaseName) {
        try (JunitReportReader reader = new JunitReportReader(new FileInputStream(SAMPLE + report), "testcase")) {
            for (Element element : reader) {
                if (testcaseName.equals(element.getAttribute("name"))) {
                    CucumberJvmHandler handler = new CucumberJvmHandler();
                    handler.setElement(element);
                    return handler;
                }
            }
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalArgumentException("No testcase \"" + testcaseName + "\" in " + report);
    }

    private static CucumberJvmHandler getHandler(String testcaseXml) {
        try (JunitReportReader reader = new JunitReportReader(
                new ByteArrayInputStream(("<testsuite>" + testcaseXml + "</testsuite>").getBytes(StandardCharsets.UTF_8)), "testcase")) {
            CucumberJvmHandler handler = new CucumberJvmHandler();
            handler.setElement(reader.iterator().next());
            return handler;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }

    // fills the steps as Bdd2Octane does: the steps after the first step that did not pass are skipped
    private static List<OctaneStep> assertScenario(CucumberJvmHandler handler, String featureName, String scenarioName, int outlineIndex,
                                                   Status... statuses) {
        OctaneFeature feature = TestUtil.parseFeatureFile(SAMPLE + "features/" + featureName + ".feature");
        return assertScenario(handler, feature, locator(), scenarioName, outlineIndex, statuses);
    }

    private static List<OctaneStep> assertScenario(CucumberJvmHandler handler, OctaneFeature feature, OctaneFeatureLocator locator,
                                                   String scenarioName, int outlineIndex, Status... statuses) {
        Assert.assertEquals("handler can get back scenario name", scenarioName, handler.getScenarioName(feature, locator));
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

    private static OctaneFeature writeFeature(String fileName, String... lines) throws IOException {
        Path featureFile = Paths.get("target", "cucumber-jvm", fileName);
        Files.createDirectories(featureFile.getParent());
        Files.write(featureFile, (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
        return TestUtil.parseFeatureFile(featureFile.toString());
    }

    // a step result of the junit plugin: the step and its status separated by dots
    private static String stepResult(String step, String status) {
        StringBuilder line = new StringBuilder(step).append("..");
        while (line.length() < 76) {
            line.append('.');
        }
        return line.append(status).append('\n').toString();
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
}
