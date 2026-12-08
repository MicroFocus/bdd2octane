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
import javax.xml.stream.XMLStreamException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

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
                "  Scenario: No steps and before hook fails",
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
}
