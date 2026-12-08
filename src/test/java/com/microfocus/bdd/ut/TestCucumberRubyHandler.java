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

import com.microfocus.bdd.CucumberRubyHandler;
import com.microfocus.bdd.api.Element;
import com.microfocus.bdd.JunitReportReader;
import com.microfocus.bdd.api.OctaneFeature;
import com.microfocus.bdd.api.OctaneScenario;
import com.microfocus.bdd.api.OctaneStep;
import com.microfocus.bdd.api.Status;
import org.junit.Assert;
import org.junit.Test;

import javax.xml.stream.XMLStreamException;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import static com.microfocus.bdd.api.Status.FAILED;
import static com.microfocus.bdd.api.Status.PASSED;
import static com.microfocus.bdd.api.Status.SKIPPED;

public class TestCucumberRubyHandler {
    private static final String SAMPLE = "src/test/resources/cucumber-ruby/12.0.1/";

    @Test
    public void testRubyHandler() throws FileNotFoundException, XMLStreamException {
        CucumberRubyHandler handler = new CucumberRubyHandler();
        Iterator<Element> element = new JunitReportReader(new FileInputStream("src/test/resources/cucumber-ruby/TEST-features-gherkin_sample_all_passed.xml"),
                "testcase").iterator();
        handler.setElement(element.next());
        Assert.assertEquals("test case has correct feature name",
                "Some terse yet descriptive text of what is desired like bla bla 3 examples", handler.getFeatureName().get());
        Assert.assertEquals("test case has correct scenario name",
                "Some determinable business situation",
                handler.getScenarioName(null));
    }

    @Test
    public void testLineOfAnotherStep() {
        // e.g. the feature file changed after the run: the first step with the name of the failed step fails
        for (int line : new int[]{42, 43}) {
            // line 42 is "Scenario: Repeated identical steps", line 43 is "Given a passing step"
            CucumberRubyHandler handler = getHandler(testcase("Latest basics", "Repeated identical steps",
                    "features/basics.feature:" + line + ":in `the counter is incremented'"));
            assertScenario(handler, sampleFeature("basics"), "Repeated identical steps", 0, PASSED, PASSED, FAILED, SKIPPED, SKIPPED);
        }
    }

    @Test
    public void testRepeatedStepsInBackgrounds() throws IOException {
        // all the steps are "a passing step": the line of the failure tells them apart
        OctaneFeature feature = repeatedStepsFeature();
        assertFailedStepAtEachLine(feature, "Repeated in backgrounds", 4, 8, 11, 12);
        assertFailedStepAtEachLine(feature, "Repeated without rule background", 4, 26, 27);
        OctaneFeature noBackground = writeFeature("cucumber-ruby-no-background.feature",
                "Feature: No background",
                "",
                "  Scenario: Repeated without background",
                "    Given a passing step",
                "    Then a passing step");
        assertFailedStepAtEachLine(noBackground, "Repeated without background", 4, 5);
    }

    @Test
    public void testOutlineRowsWithSameValues() throws IOException {
        // rows with the same values are merged in the order of the report
        OctaneFeature feature = repeatedStepsFeature();
        String outline = "Same rows <value>";
        assertOutlineRow(feature, outline, "| 1 |", 1);
        feature.findScenario(outline, 1).get().markMerged();
        assertOutlineRow(feature, outline, "| 1 |", 3);
        // all the rows with the values are merged, e.g. "cucumber --retry" reports each attempt: the first one is merged again
        feature.findScenario(outline, 3).get().markMerged();
        assertOutlineRow(feature, outline, "| 1 |", 1);
        assertOutlineRow(feature, outline, "| 2 |", 2);
    }

    @Test
    public void testOutlineNotInFeature() {
        CucumberRubyHandler handler = getHandler(testcase("Latest outlines", "Unknown <value> (outline example : | 1 |)", null));
        Assert.assertEquals("Bdd2Octane skips a testcase without scenario name", "", handler.getScenarioName(sampleFeature("outlines")));
        Assert.assertFalse(handler.getOutlineIndex().isPresent());
    }

    private static OctaneFeature sampleFeature(String name) {
        return TestUtil.parseFeatureFile(SAMPLE + "features/" + name + ".feature");
    }

    private static OctaneFeature repeatedStepsFeature() throws IOException {
        return writeFeature("cucumber-ruby-repeated.feature",
                "Feature: Repeated steps",
                "",
                "  Background:",
                "    Given a passing step",
                "",
                "  Rule: A rule",
                "    Background:",
                "      Given a passing step",
                "",
                "    Scenario: Repeated in backgrounds",
                "      Given a passing step",
                "      Then a passing step",
                "",
                "    Scenario Outline: Same rows <value>",
                "      Given a passing step",
                "",
                "      Examples:",
                "        | value |",
                "        | 1     |",
                "        | 2     |",
                "        | 1     |",
                "",
                "  Rule: Another rule",
                "",
                "    Scenario: Repeated without rule background",
                "      Given a passing step",
                "      Then a passing step");
    }

    private static OctaneFeature writeFeature(String fileName, String... lines) throws IOException {
        Path featureFile = Paths.get("target", fileName);
        Files.write(featureFile, (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
        return TestUtil.parseFeatureFile(featureFile.toString());
    }

    // fails the scenario at each of the given lines of its steps, which are all "a passing step"
    private static void assertFailedStepAtEachLine(OctaneFeature feature, String scenarioName, int... stepLines) {
        for (int i = 0; i < stepLines.length; i++) {
            CucumberRubyHandler handler = getHandler(testcase(feature.getName(), scenarioName,
                    "features/a.feature:" + stepLines[i] + ":in `a passing step'"));
            Status[] statuses = new Status[stepLines.length];
            Arrays.fill(statuses, 0, i, PASSED);
            statuses[i] = FAILED;
            Arrays.fill(statuses, i + 1, statuses.length, SKIPPED);
            assertScenario(handler, feature, scenarioName, 0, statuses);
        }
    }

    private static void assertOutlineRow(OctaneFeature feature, String outline, String row, int outlineIndex) {
        CucumberRubyHandler handler = getHandler(testcase(feature.getName(), outline + " (outline example : " + row + ")", null));
        Assert.assertEquals(outline, handler.getScenarioName(feature));
        Assert.assertEquals("outline index of " + row, outlineIndex, handler.getOutlineIndex().orElse(0));
    }

    // a testcase that failed at the step location, or passed if the location is null
    private static String testcase(String classname, String name, String failedStepLocation) {
        String failure = failedStepLocation == null ? ""
                : "<failure message=\"failed\" type=\"failed\"><![CDATA[error (RuntimeError)\n" + failedStepLocation + "]]></failure>";
        return "<testcase classname=\"" + classname + "\" name=\"" + name.replace("<", "&lt;").replace(">", "&gt;")
                + "\" time=\"0\">" + failure + "</testcase>";
    }

    private static CucumberRubyHandler getHandler(String testcaseXml) {
        String report = "<?xml version=\"1.0\"?><testsuite>" + testcaseXml + "</testsuite>";
        try (JunitReportReader reader = new JunitReportReader(
                new ByteArrayInputStream(report.getBytes(StandardCharsets.UTF_8)), "testcase")) {
            CucumberRubyHandler handler = new CucumberRubyHandler();
            handler.setElement(reader.iterator().next());
            return handler;
        } catch (IOException | XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void assertScenario(CucumberRubyHandler handler, OctaneFeature feature, String scenarioName, int outlineIndex,
                                       Status... statuses) {
        Assert.assertEquals("handler can get back scenario name", scenarioName, handler.getScenarioName(feature));
        Assert.assertEquals("handler can get back outline index", outlineIndex, handler.getOutlineIndex().orElse(0));
        OctaneScenario scenario = feature.getScenarios(scenarioName).get(Math.max(outlineIndex - 1, 0));
        Assert.assertEquals("handler can get back step statuses", Arrays.asList(statuses), fillSteps(handler, scenario));
    }

    // as Bdd2Octane does, the steps after the first step that did not pass are skipped
    private static List<Status> fillSteps(CucumberRubyHandler handler, OctaneScenario scenario) {
        List<Status> statuses = new ArrayList<>();
        for (OctaneStep step : scenario.getSteps()) {
            if (statuses.isEmpty() || statuses.get(statuses.size() - 1) == PASSED) {
                handler.fillStep(step);
                statuses.add(step.getStatus());
            } else {
                statuses.add(SKIPPED);
            }
        }
        return statuses;
    }
}
