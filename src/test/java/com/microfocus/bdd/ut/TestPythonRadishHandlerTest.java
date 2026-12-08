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
import com.microfocus.bdd.gherkin.GherkinMultiLingualService;
import com.microfocus.bdd.util.GherkinDocumentUtil;
import org.junit.Assert;
import org.junit.Test;

import javax.xml.stream.XMLStreamException;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;

import static com.microfocus.bdd.api.Status.PASSED;
import static com.microfocus.bdd.api.Status.SKIPPED;

public class TestPythonRadishHandlerTest {

    @Test
    public void testPythonRadishHandlerWithAllPass() throws FileNotFoundException, XMLStreamException {
        PythonRadishHandler pythonRadishHandler = new PythonRadishHandler();
        Iterator<Element> it = new JunitReportReader(
                new FileInputStream("src/test/resources/python-radish/python-radish-all-pass-1.xml"),
                "testcase").iterator();
        FeatureFileMeta featureFileMeta = new FeatureFileMeta("src/test/resources/features/robustgherkin.feature",
                GherkinMultiLingualService.DEFAULT_LANGUAGE);
        OctaneFeature octaneFeature = GherkinDocumentUtil.generateSkeletonFeature(featureFileMeta);

        Element element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct feature name", "Some terse yet descriptive text of what is desired like bla bla", pythonRadishHandler.getFeatureName().get());
        Assert.assertEquals("test case has correct scenario name", "Some determinable business situation", pythonRadishHandler.getScenarioName(octaneFeature));

        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "Some another scenario 2", pythonRadishHandler.getScenarioName(octaneFeature));

        //test scenario name with outline
        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "feeding a cow <name> yum yum yum", pythonRadishHandler.getScenarioName(octaneFeature));


        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "feeding a cow <name> yum yum yum", pythonRadishHandler.getScenarioName(octaneFeature));

    }

    @Test
    public void testPythonRadishHandlerWithSameNameOutlineFail() throws FileNotFoundException, XMLStreamException {
        PythonRadishHandler pythonRadishHandler = new PythonRadishHandler();
        Iterator<Element> it = new JunitReportReader(
                new FileInputStream("src/test/resources/python-radish/python-radish-same-name-outline-fail.xml"),
                "testcase").iterator();
        FeatureFileMeta featureFileMeta = new FeatureFileMeta("src/test/resources/features/robustgherkin03.feature",
                GherkinMultiLingualService.DEFAULT_LANGUAGE);
        OctaneFeature octaneFeature = GherkinDocumentUtil.generateSkeletonFeature(featureFileMeta);

        Element element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct feature name", "Some terse yet descriptive text of what is desired like bla bla", pythonRadishHandler.getFeatureName().get());
        Assert.assertEquals("test case has correct scenario name", "Some determinable business situation", pythonRadishHandler.getScenarioName(octaneFeature));

        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "Some another scenario 2", pythonRadishHandler.getScenarioName(octaneFeature));

        //test scenario name with outline
        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "feeding a cow <name> yum yum yum", pythonRadishHandler.getScenarioName(octaneFeature));

        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "feeding a cow <name> yum yum yum", pythonRadishHandler.getScenarioName(octaneFeature));


        element = it.next();
        pythonRadishHandler.setElement(element);
        Assert.assertEquals("test case has correct scenario name", "feeding a cow <name> yum yum yum", pythonRadishHandler.getScenarioName(octaneFeature));

    }

    // reports of radish-bdd 0.18.4 (--junit-xml): features of the sample in the 0.18.4 folder, reports of the failures written by hand
    private static final String SAMPLE = "src/test/resources/python-radish/0.18.4/";

    @Test
    public void testFailureWithoutMessage() {
        // radish always writes the failed step as the message, without it the failed step is unknown: skipped, never passed
        PythonRadishHandler handler = getHandler("<testcase classname=\"Latest basics\" name=\"Middle step fails\" time=\"0.000\">"
                + "<failure type=\"AssertionError\"><![CDATA[Given the background is ready\nGiven a passing step\n\nTraceback (most recent call last):\n"
                + "AssertionError\n]]></failure></testcase>");
        assertScenario(handler, sampleFeature("features/basics.feature"), "Middle step fails", SKIPPED, SKIPPED, SKIPPED, SKIPPED);
    }

    @Test
    public void testFailedStepRepeatedMoreOftenThanInFeature() {
        // e.g. the executed steps include steps that are not in the feature file, such as the steps of a precondition
        PythonRadishHandler handler = getHandler("<testcase classname=\"Latest basics\" name=\"Middle step fails\" time=\"0.000\">"
                + "<failure type=\"AssertionError\" message=\"Given a passing step\"><![CDATA[Given a passing step\nGiven the background is ready\n"
                + "Given a passing step\nGiven a passing step\n\nTraceback (most recent call last):\nAssertionError\n]]></failure></testcase>");
        assertScenario(handler, sampleFeature("features/basics.feature"), "Middle step fails", SKIPPED, SKIPPED, SKIPPED, SKIPPED);
    }

    private static OctaneFeature sampleFeature(String file) {
        return TestUtil.parseFeatureFile(SAMPLE + file);
    }

    private static PythonRadishHandler getHandler(String testcaseXml) {
        try (JunitReportReader reader = new JunitReportReader(
                new ByteArrayInputStream(("<testsuite>" + testcaseXml + "</testsuite>").getBytes(StandardCharsets.UTF_8)), "testcase")) {
            PythonRadishHandler handler = new PythonRadishHandler();
            handler.setElement(reader.iterator().next());
            return handler;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }

    // fills the steps as Bdd2Octane does: the steps after the first step that did not pass are skipped
    private static void assertScenario(PythonRadishHandler handler, OctaneFeature feature, String scenarioName, Status... statuses) {
        Assert.assertEquals("handler can get back scenario name", scenarioName, handler.getScenarioName(feature));
        List<OctaneStep> steps = feature.getScenarios(scenarioName).get(0).getSteps();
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
    }
}
