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

import com.microfocus.bdd.Bdd2Octane;
import com.microfocus.bdd.CucumberJsHandler;
import com.microfocus.bdd.JunitReportReader;
import com.microfocus.bdd.api.Element;
import com.microfocus.bdd.api.OctaneFeature;
import com.microfocus.bdd.api.OctaneScenario;
import com.microfocus.bdd.api.OctaneStep;
import com.microfocus.bdd.api.Status;
import org.junit.Assert;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.microfocus.bdd.api.Status.FAILED;
import static com.microfocus.bdd.api.Status.PASSED;
import static com.microfocus.bdd.api.Status.SKIPPED;

public class TestCucumberJsHandler {
    private static final String SAMPLE = "src/test/resources/cucumber-js/13.3.0/";
    private static final String REPORT = "reports/junit.xml";

    @Test
    public void testPassedScenario() {
        CucumberJsHandler handler = getHandler(REPORT, "All steps pass");
        Assert.assertEquals("handler can get back feature name", "Latest basics", handler.getFeatureName().get());
        Assert.assertFalse("the report has no feature file", handler.getFeatureFile().isPresent());
        assertScenario(handler, "basics.feature", "All steps pass", 0, PASSED, PASSED, PASSED, PASSED);
    }

    @Test
    public void testFailedScenario() {
        assertScenario(getHandler(REPORT, "Middle step fails"), "basics.feature", "Middle step fails", 0,
                PASSED, PASSED, FAILED, SKIPPED);
    }

    @Test
    public void testUndefinedPendingAndAmbiguousStepsFail() {
        for (String scenario : Arrays.asList("Undefined step", "Pending step", "Ambiguous step")) {
            assertScenario(getHandler(REPORT, scenario), "basics.feature", scenario, 0, PASSED, PASSED, FAILED, SKIPPED);
        }
    }

    @Test
    public void testSkippedScenario() {
        assertScenario(getHandler(REPORT, "Skipped scenario"), "basics.feature", "Skipped scenario", 0,
                PASSED, PASSED, SKIPPED, SKIPPED);
    }

    @Test
    public void testRepeatedIdenticalSteps() {
        assertScenario(getHandler(REPORT, "Repeated identical steps"), "basics.feature", "Repeated identical steps", 0,
                PASSED, PASSED, PASSED, FAILED, SKIPPED);
    }

    @Test
    public void testOutlineScenario() {
        assertScenario(getHandler(REPORT, "Eating <eat> of <start> cucumbers - Few - #1.2: Eating 5 of 20 cucumbers"),
                "outlines.feature", "Eating <eat> of <start> cucumbers", 2, PASSED, PASSED, PASSED, FAILED);
    }

    @Test
    public void testTwoOutlineScenarioWithSameName() {
        // both rows are named "Eating 5 of 12 cucumbers"
        assertScenario(getHandler(REPORT, "Eating <eat> of <start> cucumbers - Few - #1.1: Eating 5 of 12 cucumbers"),
                "outlines.feature", "Eating <eat> of <start> cucumbers", 1, PASSED, PASSED, PASSED, PASSED);
        assertScenario(getHandler(REPORT, "Eating <eat> of <start> cucumbers - Many - #2.2: Eating 5 of 12 cucumbers"),
                "outlines.feature", "Eating <eat> of <start> cucumbers", 4, PASSED, PASSED, PASSED, FAILED);
    }

    @Test
    public void testOutlineWithoutParametersInItsName() {
        // neither the outline name has parameters nor the Examples have a name
        assertScenario(getHandler(REPORT, "Counting cucumbers - #1.1"), "outlines.feature", "Counting cucumbers", 1,
                PASSED, PASSED, PASSED);
    }

    @Test
    public void testRuleScenario() {
        assertScenario(getHandler(REPORT, "First rule - Rule scenario fails"), "rules.feature", "Rule scenario fails", 0,
                PASSED, PASSED, PASSED, FAILED);
    }

    @Test
    public void testScenarioOfAnotherFeature() {
        CucumberJsHandler handler = getHandler(REPORT, "Second rule - Rule scenario passes");
        Assert.assertNull("handler cannot find a scenario of another feature",
                handler.getScenarioName(TestUtil.parseFeatureFile(SAMPLE + "features/basics.feature")));
        Assert.assertFalse("handler has no outline index", handler.getOutlineIndex().isPresent());
    }

    @Test
    public void testStepNotInReport() {
        // the third step of "Shared scenario name" is not the third step result of "All steps pass"
        CucumberJsHandler handler = getHandler(REPORT, "All steps pass");
        OctaneScenario scenario = TestUtil.parseFeatureFile(SAMPLE + "features/basics.feature")
                .getScenarios("Shared scenario name").get(0);
        Assert.assertEquals("handler skips a step that is not in the report",
                Arrays.asList(PASSED, PASSED, SKIPPED), fillSteps(handler, scenario));
    }

    @Test
    public void testNameAndTestCaseElement() {
        CucumberJsHandler handler = new CucumberJsHandler();
        Assert.assertEquals("cucumber-js", handler.getName());
        Assert.assertEquals("testcase", handler.getTestCaseElementName());
    }

    @Test
    public void testErrorMessages() {
        Assert.assertEquals("the failure of a failed step is its error message",
                "AssertionError [ERR_ASSERTION]: middle step failure\n    at World.<anonymous> (/work/features/step_definitions/steps.js:37:10)",
                errorMessage(getFailedStep(getHandler(REPORT, "Middle step fails"), "Middle step fails")));
        Assert.assertTrue("the failure of a step raising an error is its error message",
                errorMessage(getFailedStep(getHandler(REPORT, "Step raises an error"), "Step raises an error"))
                        .startsWith("TypeError: unexpected error"));
        for (String status : Arrays.asList("undefined", "pending", "ambiguous")) {
            String scenario = Character.toUpperCase(status.charAt(0)) + status.substring(1) + " step";
            Assert.assertEquals("an empty failure is replaced with the step status", "The step is " + status,
                    errorMessage(getFailedStep(getHandler(REPORT, scenario), scenario)));
        }
    }

    @Test
    public void testFailureMessageAttribute() {
        CucumberJsHandler handler = getHandler(testcase("Feature A", "Scenario A",
                "<failure message=\"the message\"/><system-out>Given step one..........failed</system-out>"));
        OctaneStep step = givenStepOne();
        handler.fillStep(step);
        Assert.assertEquals(FAILED, step.getStatus());
        Assert.assertEquals("the message attribute is used when the failure has no text", "the message", errorMessage(step));
    }

    @Test
    public void testDataTableAndDocString() {
        assertScenario(getHandler(REPORT, "Data table and doc string"), "basics.feature", "Data table and doc string", 0,
                PASSED, PASSED, PASSED, PASSED);
    }

    @Test
    public void testBeforeHookFails() {
        // the steps are reported as skipped and the testcase has a failure
        assertScenario(getHandler(REPORT, "Before hook fails"), "hooks.feature", "Before hook fails", 0, SKIPPED, SKIPPED);
    }

    @Test
    public void testAfterHookFails() {
        // the steps are reported as passed, but the testcase failed: it must not be reported as passed
        assertScenario(getHandler(REPORT, "After hook fails"), "hooks.feature", "After hook fails", 0, SKIPPED, SKIPPED);
    }

    @Test
    public void testErrorElementWithoutFailedStep() {
        CucumberJsHandler handler = getHandler(testcase("Feature A", "Scenario A",
                "<error message=\"boom\"/><system-out>Given step one..........passed</system-out>"));
        OctaneStep step = givenStepOne();
        handler.fillStep(step);
        Assert.assertEquals("a testcase with an error and no failed step is not passed", SKIPPED, step.getStatus());
    }

    @Test
    public void testUnknownStatusIsSkipped() {
        CucumberJsHandler handler = getHandler(testcase("Feature A", "Scenario A",
                "<system-out>Given step one..........unknown</system-out>"));
        OctaneStep step = givenStepOne();
        handler.fillStep(step);
        Assert.assertEquals(SKIPPED, step.getStatus());
    }

    @Test
    public void testSystemOutWithoutStepResults() {
        // e.g. console output of the test run instead of step results
        CucumberJsHandler handler = getHandler(testcase("Feature A", "Scenario A",
                "<system-out>some console output\nGiven step one..........passed</system-out>"));
        OctaneStep step = givenStepOne();
        handler.fillStep(step);
        Assert.assertEquals("steps are skipped if system-out is not a list of step results", SKIPPED, step.getStatus());
    }

    @Test
    public void testRunHookTestcase() {
        // a failed BeforeAll or AfterAll hook is a testcase named after the hook location, without classname
        CucumberJsHandler handler = getHandler("<testcase name=\"features/step_definitions/steps.js:10\" time=\"0\">"
                + "<failure type=\"Error\" message=\"after all failure\"/></testcase>");
        Assert.assertFalse("a run hook has no feature", handler.getFeatureName().isPresent());
        Assert.assertNull("a run hook has no scenario",
                handler.getScenarioName(TestUtil.parseFeatureFile(SAMPLE + "features/rules.feature")));
        Assert.assertFalse(handler.getOutlineIndex().isPresent());
    }

    @Test
    public void testHandlerReusedForAllTestcases() throws Exception {
        // Bdd2Octane uses one handler for all the testcases of a report
        CucumberJsHandler handler = new CucumberJsHandler();
        int outlineRows = 0;
        try (JunitReportReader reader = new JunitReportReader(new FileInputStream(SAMPLE + REPORT), "testcase")) {
            for (Element element : reader) {
                handler.setElement(element);
                String featureFile = handler.getFeatureName().get().replace("Latest ", "") + ".feature";
                OctaneFeature feature = TestUtil.parseFeatureFile(SAMPLE + "features/" + featureFile);
                String scenarioName = handler.getScenarioName(feature);
                Assert.assertNotNull("handler finds the scenario of " + element.getAttribute("name"), scenarioName);
                int outlineIndex = handler.getOutlineIndex().orElse(0);
                outlineRows += outlineIndex > 0 ? 1 : 0;
                OctaneScenario scenario = feature.getScenarios(scenarioName).get(Math.max(outlineIndex - 1, 0));
                for (OctaneStep step : scenario.getSteps()) {
                    handler.fillStep(step);
                    Assert.assertNotEquals("step " + step.getCompleteStepName() + " of " + element.getAttribute("name")
                            + " is in the report", null, step.getStatus());
                }
            }
        }
        Assert.assertEquals("all the Examples rows have an outline index", 5, outlineRows);
    }

    @Test
    public void testReportOfOneExamplesRow() throws Exception {
        // e.g. "cucumber-js features/outlines.feature:19" runs the last row of "Many" only
        String report = new String(Files.readAllBytes(Paths.get(SAMPLE + REPORT)), StandardCharsets.UTF_8);
        int start = report.indexOf("<testcase classname=\"Latest outlines\" name=\"Eating &lt;eat> of &lt;start> cucumbers - Many - #2.2");
        String row = report.substring(start, report.indexOf("</testcase>", start) + "</testcase>".length());
        Path reportFile = Paths.get("target", "cucumber-js-one-examples-row.xml");
        Path resultFile = Paths.get("target", "cucumber-js-one-examples-row-result.xml");
        Files.write(reportFile, ("<?xml version=\"1.0\"?>\n<testsuite name=\"Cucumber\">\n" + row + "\n</testsuite>\n")
                .getBytes(StandardCharsets.UTF_8));

        new Bdd2Octane(Collections.singletonList(reportFile.toString()),
                Collections.singletonList(SAMPLE + "features/outlines.feature"), resultFile.toString(), "cucumber-js").run();

        Document result = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(resultFile.toFile());
        NodeList scenarios = result.getElementsByTagName("scenario");
        Assert.assertEquals("only the reported row is in the result", 1, scenarios.getLength());
        org.w3c.dom.Element scenario = (org.w3c.dom.Element) scenarios.item(0);
        Assert.assertEquals("the row is matched by its number, not by its order", "4", scenario.getAttribute("outlineIndex"));
        NodeList steps = scenario.getElementsByTagName("step");
        List<String> statuses = new ArrayList<>();
        for (int i = 0; i < steps.getLength(); i++) {
            statuses.add(((org.w3c.dom.Element) steps.item(i)).getAttribute("status"));
        }
        Assert.assertEquals(Arrays.asList("passed", "passed", "passed", "failed"), statuses);
        Assert.assertEquals("Then I should have 8 cucumbers", ((org.w3c.dom.Element) steps.item(3)).getAttribute("name"));
    }

    private static String errorMessage(OctaneStep step) {
        StringWriter xml = new StringWriter();
        try {
            XMLStreamWriter writer = XMLOutputFactory.newInstance().createXMLStreamWriter(xml);
            step.writeToXml(writer);
            writer.flush();
        } catch (XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        String text = xml.toString();
        return text.substring(text.indexOf("<![CDATA[") + "<![CDATA[".length(), text.indexOf("]]>"));
    }

    private static OctaneStep givenStepOne() {        return new OctaneStep("Given", "step one", "Context", Optional.empty(), Optional.empty());
    }

    private static String testcase(String classname, String name, String content) {
        return "<testcase classname=\"" + classname + "\" name=\"" + name + "\" time=\"0\">" + content + "</testcase>";
    }

    private static CucumberJsHandler getHandler(String testcaseXml) {
        String report = "<?xml version=\"1.0\"?><testsuite name=\"Cucumber\">" + testcaseXml + "</testsuite>";
        try (JunitReportReader reader = new JunitReportReader(
                new ByteArrayInputStream(report.getBytes(StandardCharsets.UTF_8)), "testcase")) {
            CucumberJsHandler handler = new CucumberJsHandler();
            handler.setElement(reader.iterator().next());
            return handler;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }

    private static OctaneStep getFailedStep(CucumberJsHandler handler, String scenarioName) {
        OctaneFeature feature = TestUtil.parseFeatureFile(SAMPLE + "features/basics.feature");
        Assert.assertEquals(scenarioName, handler.getScenarioName(feature));
        for (OctaneStep step : feature.getScenarios(scenarioName).get(0).getSteps()) {
            handler.fillStep(step);
            if (step.getStatus() == FAILED) {
                return step;
            }
        }
        throw new AssertionError("No failed step in " + scenarioName);
    }

    private static CucumberJsHandler getHandler(String report, String testcaseName) {
        try (JunitReportReader reader = new JunitReportReader(new FileInputStream(SAMPLE + report), "testcase")) {
            for (Element element : reader) {
                if (testcaseName.equals(element.getAttribute("name"))) {
                    CucumberJsHandler handler = new CucumberJsHandler();
                    handler.setElement(element);
                    return handler;
                }
            }
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalArgumentException("No testcase \"" + testcaseName + "\" in " + report);
    }

    private static void assertScenario(CucumberJsHandler handler, String featureFile, String scenarioName, int outlineIndex,
                                       Status... statuses) {
        OctaneFeature feature = TestUtil.parseFeatureFile(SAMPLE + "features/" + featureFile);
        Assert.assertEquals("handler can get back scenario name", scenarioName, handler.getScenarioName(feature));
        Assert.assertEquals("handler can get back outline index", outlineIndex, handler.getOutlineIndex().orElse(0));
        OctaneScenario scenario = feature.getScenarios(scenarioName).get(Math.max(outlineIndex - 1, 0));
        Assert.assertEquals("handler can get back step statuses", Arrays.asList(statuses), fillSteps(handler, scenario));
    }

    private static List<Status> fillSteps(CucumberJsHandler handler, OctaneScenario scenario) {
        List<Status> statuses = new ArrayList<>();
        for (OctaneStep step : scenario.getSteps()) {
            handler.fillStep(step);
            statuses.add(step.getStatus());
        }
        return statuses;
    }
}