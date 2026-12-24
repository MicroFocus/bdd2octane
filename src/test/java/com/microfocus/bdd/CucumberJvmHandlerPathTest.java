package com.microfocus.bdd;

import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import static org.junit.Assert.*;

/**
 * Regression tests for CucumberJvmHandler feature-location extraction.
 */
public class CucumberJvmHandlerPathTest {

    private final CucumberJvmHandler handler = new CucumberJvmHandler();

    private void parse(String line) throws Exception {
        Method method = CucumberJvmHandler.class.getDeclaredMethod("extractFeatureFilePath", String.class);
        method.setAccessible(true);
        try {
            method.invoke(handler, line);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw ex;
        }
    }

    private String field(String name) throws Exception {
        Field field = CucumberJvmHandler.class.getDeclaredField(name);
        field.setAccessible(true);
        return (String) field.get(handler);
    }

    @Test
    public void extractsStandardClasspathLocation() throws Exception {
        parse("at ✽.an example step(classpath:features/example.feature:12)");
        assertEquals("an example step", field("failedStep"));
        assertEquals("classpath:features/example.feature", field("featureFile"));
        assertEquals("12", field("failedLineNum"));
    }

    @Test
    public void supportsLiteralParenthesesInDirectory() throws Exception {
        parse("at ✽.an example step(classpath:features/Group (1234)/example.feature:12)");
        assertEquals("an example step", field("failedStep"));
        assertEquals("classpath:features/Group (1234)/example.feature", field("featureFile"));
        assertEquals("12", field("failedLineNum"));
    }

    @Test
    public void preservesEncodedCharactersForDownstreamMatching() throws Exception {
        parse("at ✽.an example step(classpath:features/Group%20%281234%29/example.feature:12)");
        assertEquals("classpath:features/Group%20%281234%29/example.feature", field("featureFile"));
        assertEquals("12", field("failedLineNum"));
    }

    @Test
    public void supportsWindowsFileUri() throws Exception {
        parse("at ✽.an example step(file:///C:/tests/Group (1234)/example.feature:12)");
        assertEquals("file:///C:/tests/Group (1234)/example.feature", field("featureFile"));
        assertEquals("12", field("failedLineNum"));
    }

    @Test
    public void missingLineNumberDoesNotThrowOrPartiallyUpdate() throws Exception {
        parse("at ✽.an example step(classpath:features/example.feature)");
        assertNull(field("featureFile"));
        assertNull(field("failedLineNum"));
        assertNull(field("failedStep"));
    }

    @Test
    public void missingClosingParenthesisDoesNotThrowOrPartiallyUpdate() throws Exception {
        parse("at ✽.an example step(classpath:features/example.feature:12");
        assertNull(field("featureFile"));
        assertNull(field("failedLineNum"));
        assertNull(field("failedStep"));
    }
}
