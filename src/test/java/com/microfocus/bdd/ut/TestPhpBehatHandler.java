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
import com.microfocus.bdd.PhpBehatHandler;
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
import java.util.List;
import java.util.stream.Collectors;

import static com.microfocus.bdd.api.Status.FAILED;
import static com.microfocus.bdd.api.Status.PASSED;
import static com.microfocus.bdd.api.Status.SKIPPED;

public class TestPhpBehatHandler {
    private static final String SAMPLE = "src/test/resources/php-behat/4.1.1/";

    private OctaneFeature octaneFeature;

    @Before
    public void setup() {
        octaneFeature = TestUtil.parseFeatureFile("src/test/resources/features/StandardRobustGherkin.feature");
    }

    @Test
    public void testFailedScenario() {
        PhpBehatHandler handler = new PhpBehatHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/php-behat/fail-assert-1.xml", "testcase", 1);
        handler.setElement(element);
        Assert.assertEquals("testcase status should be failed", "failed", element.getAttribute("status"));
        Assert.assertTrue("Failed step contains correct error message",
                element.getChild("failure").get().getAttribute("message").contains("This step failed so we skipped it"));
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "Some determinable business situation", handler.getScenarioName(octaneFeature));
    }

    @Test
    public void testPassedScenario() {
        PhpBehatHandler handler = new PhpBehatHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/php-behat/all-pass-1.xml", "testcase", 1);
        handler.setElement(element);
        Assert.assertEquals("testcase status should be passed", "passed", element.getAttribute("status"));
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "Some determinable business situation", handler.getScenarioName(octaneFeature));
    }

    @Test
    public void testScenarioOutline() {
        PhpBehatHandler handler = new PhpBehatHandler();
        Element element = TestUtil.getXmlElement("src/test/resources/php-behat/all-pass-1.xml", "testcase", 3);
        handler.setElement(element);
        Assert.assertEquals("handler can get back feature name",
                "Some terse yet descriptive text of what is desired like bla bla", handler.getFeatureName().get());
        Assert.assertEquals("handler can get back scenario name",
                "feeding a cow <name> yum yum yum", handler.getScenarioName(octaneFeature));
    }

    @Test
    public void testNameAndFeature() {
        PhpBehatHandler handler = getHandler("Latest basics", "Middle step fails");
        Assert.assertEquals("php-behat", handler.getName());
        Assert.assertEquals("testcase", handler.getTestCaseElementName());
        Assert.assertEquals("Latest basics", handler.getFeatureName().get());
        Assert.assertFalse(handler.getFeatureFile().isPresent());
    }

    @Test
    public void testFailedSteps() {
        for (String scenario : Arrays.asList("Middle step fails", "Step raises an error", "Ambiguous step")) {
            List<OctaneStep> steps = assertScenario(getHandler("Latest basics", scenario), sampleFeature("basics"), scenario, 0,
                    PASSED, PASSED, FAILED, SKIPPED);
            Assert.assertTrue(scenario, stepXml(steps.get(2)).contains(steps.get(2).getCompleteStepName() + ": "));
        }
    }

    @Test
    public void testUndefinedAndPendingSteps() {
        List<OctaneStep> steps = assertScenario(getHandler("Latest basics", "Undefined step"), sampleFeature("basics"), "Undefined step", 0,
                PASSED, PASSED, FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(2)).contains("undefined: When a step without any definition"));
        steps = assertScenario(getHandler("Latest basics", "Pending step"), sampleFeature("basics"), "Pending step", 0,
                PASSED, PASSED, FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(2)).contains("pending: When a pending step: TODO: write pending definition"));
    }

    @Test
    public void testRepeatedIdenticalSteps() {
        // "And the counter is incremented: counter incremented more than once"
        assertScenario(getHandler("Latest basics", "Repeated identical steps"), sampleFeature("basics"), "Repeated identical steps", 0,
                PASSED, PASSED, PASSED, FAILED, SKIPPED);
    }

    @Test
    public void testFailedStepIsMatchedByItsWholeName() throws IOException {
        // "Given a passing step" is not the failed step "Then a passing step and more"
        PhpBehatHandler handler = getHandler(testcase("Prefix of a step", "failed",
                "<failure message=\"Then a passing step and more: error (RuntimeException)\"></failure>"));
        assertScenario(handler, behatFeature(), "Prefix of a step", 0, PASSED, FAILED);
    }

    @Test
    public void testFailedStepsOfAllKinds() throws IOException {
        // the messages of Behat 4.1.1: a step of a background, of a rule background, with a doc string, with * and But
        assertScenario(getHandler(testcase("All steps pass", "failed",
                "<failure message=\"Given the background is ready: background failure (RuntimeException)\"></failure>")),
                sampleFeature("basics"), "All steps pass", 0, FAILED, SKIPPED, SKIPPED, SKIPPED);
        assertScenario(getHandler(testcase("Rule scenario fails", "failed",
                "<failure message=\"Given a rule background step: background failure (RuntimeException)\"></failure>")),
                sampleFeature("rules"), "Rule scenario fails", 0, PASSED, FAILED, SKIPPED, SKIPPED);
        assertScenario(getHandler(testcase("Data table and doc string", "failed",
                "<failure message=\"And the following note:: note is incomplete (RuntimeException)\"></failure>")),
                sampleFeature("basics"), "Data table and doc string", 0, PASSED, PASSED, FAILED, SKIPPED);
        assertScenario(getHandler(testcase("Star and but steps", "failed",
                "<failure message=\"* a step that fails with &quot;star failure&quot;: star failure (RuntimeException)\"></failure>")),
                behatFeature(), "Star and but steps", 0, PASSED, FAILED, SKIPPED);
        assertScenario(getHandler(testcase("Star and but steps", "failed",
                "<failure message=\"But a final passing step: error (RuntimeException)\"></failure>")),
                behatFeature(), "Star and but steps", 0, PASSED, PASSED, FAILED);
    }

    @Test
    public void testSkippedScenario() {
        // e.g. behat --dry-run
        assertScenario(getHandler(testcase("All steps pass", "skipped", "")), sampleFeature("basics"), "All steps pass", 0,
                SKIPPED, SKIPPED, SKIPPED, SKIPPED);
    }

    @Test
    public void testUnknownScenario() {
        Assert.assertNull(getHandler(testcase("Unknown scenario", "passed", "")).getScenarioName(sampleFeature("basics")));
    }

    @Test
    public void testScenarioHooksFail() {
        // the failure of a hook before the steps is reported on the first step, after the steps on the last step
        List<OctaneStep> steps = assertScenario(getHandler("Latest hooks", "Before hook fails"), sampleFeature("hooks"), "Before hook fails", 0,
                FAILED, SKIPPED);
        Assert.assertTrue(stepXml(steps.get(0)).contains("BeforeScenario: before hook failure (RuntimeException)"));
        steps = assertScenario(getHandler("Latest hooks", "After hook fails"), sampleFeature("hooks"), "After hook fails", 0,
                PASSED, FAILED);
        Assert.assertTrue(stepXml(steps.get(1)).contains("AfterScenario: after hook failure (RuntimeException)"));
    }

    @Test
    public void testFeatureHooksFail() {
        PhpBehatHandler handler = getHandler(testcase("Before hook fails", "skipped",
                "<failure message=\"BeforeFeature: before feature hook failure (RuntimeException)\" type=\"setup\"></failure>"));
        assertScenario(handler, sampleFeature("hooks"), "Before hook fails", 0, FAILED, SKIPPED);
        handler = getHandler(testcase("After hook fails", "passed",
                "<failure message=\"AfterFeature: after feature hook failure (RuntimeException)\" type=\"teardown\"></failure>"));
        assertScenario(handler, sampleFeature("hooks"), "After hook fails", 0, PASSED, FAILED);
    }

    @Test
    public void testStepAndAfterHookFail() throws IOException {
        // the failure of the step is reported, not the one of the hook
        PhpBehatHandler handler = getHandler(testcase("Step and after hook fail", "failed",
                "<failure message=\"Then a step that fails with &quot;step failure&quot;: step failure (RuntimeException)\"></failure>"
                        + "<failure message=\"AfterScenario: after hook failure (RuntimeException)\" type=\"teardown\"></failure>"));
        List<OctaneStep> steps = assertScenario(handler, behatFeature(), "Step and after hook fail", 0, PASSED, FAILED);
        Assert.assertTrue(stepXml(steps.get(1)).contains("step failure (RuntimeException)"));
    }

    @Test
    public void testHookFailsWithoutSteps() throws IOException {
        PhpBehatHandler handler = getHandler(testcase("No steps and before hook fails", "passed",
                "<failure message=\"BeforeScenario: before hook failure (RuntimeException)\" type=\"setup\"></failure>"));
        try {
            handler.getScenarioName(behatFeature());
            Assert.fail("the failure cannot be reported without steps");
        } catch (IllegalStateException e) {
            Assert.assertEquals("Scenario \"No steps and before hook fails\" failed outside its steps (BeforeScenario: before hook "
                    + "failure (RuntimeException)), and has no step to report the failure", e.getMessage());
        }
    }

    @Test
    public void testOutlineRows() {
        OctaneFeature feature = sampleFeature("outlines");
        String outline = "Eating <eat> of <start> cucumbers";
        assertScenario(getHandler("Latest outlines", "Eating 5 of 12 cucumbers #1"), feature, outline, 1, PASSED, PASSED, PASSED, PASSED);
        assertScenario(getHandler("Latest outlines", "Eating 5 of 20 cucumbers #2"), feature, outline, 2, PASSED, PASSED, PASSED, FAILED);
        assertScenario(getHandler("Latest outlines", "Eating 1 of 100 cucumbers #1"), feature, outline, 3, PASSED, PASSED, PASSED, PASSED);
        // the row 1 has the same name, the failed step tells them apart
        assertScenario(getHandler("Latest outlines", "Eating 5 of 12 cucumbers #2"), feature, outline, 4, PASSED, PASSED, PASSED, FAILED);
        assertScenario(getHandler("Latest outlines", "Counting cucumbers #1"), feature, "Counting cucumbers", 1, PASSED, PASSED, PASSED);
    }

    @Test
    public void testOutlineRowsWithTheSameName() throws IOException {
        // the rows with the same name are merged in the order of the report
        OctaneFeature feature = behatFeature();
        String outline = "Outline with a description <value>";
        Assert.assertEquals(1, outlineIndex(feature, outline, "Outline with a description 1 #1"));
        feature.findScenario(outline, 1).get().markMerged();
        Assert.assertEquals(2, outlineIndex(feature, outline, "Outline with a description 1 #1"));
        Assert.assertEquals(3, outlineIndex(feature, outline, "Outline with a description 2 #2"));
        feature.findScenario(outline, 2).get().markMerged();
        Assert.assertEquals("all the rows are merged", 1, outlineIndex(feature, outline, "Outline with a description 1 #1"));
        Assert.assertEquals(2, outlineIndex(feature, "Outline in a rule <value>", "Outline in a rule y #2"));
    }

    @Test
    public void testScenarioWithTheNameOfARow() throws IOException {
        // the scenario "Plain name", and the row of "Plain <v>" named "Plain name #1"
        OctaneFeature feature = behatFeature();
        Assert.assertEquals(1, outlineIndex(feature, "Plain <v>", "Plain name #1"));
        PhpBehatHandler handler = getHandler(testcase("Plain name", "passed", ""));
        Assert.assertEquals("Plain name", handler.getScenarioName(feature));
        Assert.assertFalse(handler.getOutlineIndex().isPresent());
    }

    @Test
    public void testReportOfOneExamplesRow() throws Exception {
        // "behat features/outlines.feature:19" runs the last row of "Many" only, and names it #1
        Path reportFile = Paths.get("target", "php-behat-one-examples-row.xml");
        Path resultFile = Paths.get("target", "php-behat-one-examples-row-result.xml");
        Files.write(reportFile, ("<testsuites name=\"default\"><testsuite name=\"Latest outlines\" file=\"features/outlines.feature\">"
                + "<testcase name=\"Eating 5 of 12 cucumbers #1\" classname=\"Latest outlines\" status=\"failed\" time=\"0.001\" "
                + "file=\"features/outlines.feature\" line=\"9\"><failure message=\"Then I should have 8 cucumbers: 7 != 8 "
                + "(RuntimeException)\"></failure></testcase></testsuite></testsuites>").getBytes(StandardCharsets.UTF_8));

        new Bdd2Octane(Collections.singletonList(reportFile.toString()),
                Collections.singletonList(SAMPLE + "features/outlines.feature"), resultFile.toString(), "php-behat").run();

        Document result = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(resultFile.toFile());
        NodeList scenarios = result.getElementsByTagName("scenario");
        Assert.assertEquals("only the reported row is in the result", 1, scenarios.getLength());
        org.w3c.dom.Element scenario = (org.w3c.dom.Element) scenarios.item(0);
        Assert.assertEquals("the row is matched by its failed step, not by its number", "4", scenario.getAttribute("outlineIndex"));
        NodeList steps = scenario.getElementsByTagName("step");
        Assert.assertEquals("Then I should have 8 cucumbers", ((org.w3c.dom.Element) steps.item(3)).getAttribute("name"));
        Assert.assertEquals("failed", ((org.w3c.dom.Element) steps.item(3)).getAttribute("status"));
    }

    private static OctaneFeature sampleFeature(String name) {
        return TestUtil.parseFeatureFile(SAMPLE + "features/" + name + ".feature");
    }

    private static OctaneFeature behatFeature() throws IOException {
        Path featureFile = Paths.get("target", "php-behat-cases.feature");
        Files.write(featureFile, String.join("\n",
                "Feature: Behat cases",
                "",
                "  Scenario: Step and after hook fail",
                "    Given a passing step",
                "    Then a step that fails with \"step failure\"",
                "",
                "  Scenario: No steps and before hook fails",
                "",
                "  Scenario: Prefix of a step",
                "    Given a passing step",
                "    Then a passing step and more",
                "",
                "  Scenario: Star and but steps",
                "    Given a passing step",
                "    * a step that fails with \"star failure\"",
                "    But a final passing step",
                "",
                "  Scenario: Plain name",
                "    Given a passing step",
                "",
                "  Scenario Outline: Plain <v>",
                "    Given a step that fails with \"<v>\"",
                "",
                "    Examples:",
                "      | v    |",
                "      | name |",
                "",
                "  Scenario Outline: Outline with a description <value>",
                "    This is the description of the outline.",
                "",
                "    Given a passing step",
                "",
                "    Examples: A",
                "      | value |",
                "      | 1     |",
                "",
                "    Examples: B",
                "      | value |",
                "      | 1     |",
                "      | 2     |",
                "",
                "  Rule: A rule",
                "",
                "    Scenario Outline: Outline in a rule <value>",
                "      Given a passing step",
                "",
                "      Examples:",
                "        | value |",
                "        | x     |",
                "        | y     |",
                "").getBytes(StandardCharsets.UTF_8));
        return TestUtil.parseFeatureFile(featureFile.toString());
    }

    private static String testcase(String name, String status, String failures) {
        return "<testcase name=\"" + name + "\" classname=\"Behat cases\" status=\"" + status + "\" time=\"0.000\">" + failures + "</testcase>";
    }

    private static PhpBehatHandler getHandler(String testcaseXml) {
        try (JunitReportReader reader = new JunitReportReader(
                new ByteArrayInputStream(("<testsuites>" + testcaseXml + "</testsuites>").getBytes(StandardCharsets.UTF_8)), "testcase")) {
            PhpBehatHandler handler = new PhpBehatHandler();
            handler.setElement(reader.iterator().next());
            return handler;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }

    private static PhpBehatHandler getHandler(String feature, String testcaseName) {
        try (JunitReportReader reader = new JunitReportReader(new FileInputStream(SAMPLE + "reports/default.xml"), "testcase")) {
            for (Element element : reader) {
                if (feature.equals(element.getAttribute("classname")) && testcaseName.equals(element.getAttribute("name"))) {
                    PhpBehatHandler handler = new PhpBehatHandler();
                    handler.setElement(element);
                    return handler;
                }
            }
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalArgumentException("No testcase \"" + testcaseName + "\" of " + feature);
    }

    private static int outlineIndex(OctaneFeature feature, String outline, String testcaseName) {
        PhpBehatHandler handler = getHandler(testcase(testcaseName, "passed", ""));
        Assert.assertEquals(outline, handler.getScenarioName(feature));
        return handler.getOutlineIndex().orElse(0);
    }

    // fills the steps as Bdd2Octane does: the steps after the first step that did not pass are skipped
    private static List<OctaneStep> assertScenario(PhpBehatHandler handler, OctaneFeature feature, String scenarioName,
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
}
