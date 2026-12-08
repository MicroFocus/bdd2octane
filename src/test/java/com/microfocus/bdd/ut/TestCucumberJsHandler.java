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

import com.microfocus.bdd.CucumberJsHandler;
import com.microfocus.bdd.JunitReportReader;
import com.microfocus.bdd.api.Element;
import com.microfocus.bdd.api.OctaneFeature;
import com.microfocus.bdd.api.OctaneScenario;
import com.microfocus.bdd.api.OctaneStep;
import com.microfocus.bdd.api.Status;
import org.junit.Assert;
import org.junit.Test;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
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
    public void testFailureMessageAttribute() {
        CucumberJsHandler handler = getHandler(testcase("Feature A", "Scenario A",
                "<failure message=\"the message\"/><system-out>Given step one..........failed</system-out>"));
        OctaneStep step = givenStepOne();
        handler.fillStep(step);
        Assert.assertEquals(FAILED, step.getStatus());
        Assert.assertEquals("the message attribute is used when the failure has no text", "the message", errorMessage(step));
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
