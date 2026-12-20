package com.pdg.adventure.support;

import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * For a test that causes a failure on purpose: the errors it makes a class log are kept out of the console, and the
 * test fails if one of them is not logged. Any other error is still shown.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(ExpectedLogErrorsExtension.class)
public @interface ExpectedLogErrors {

    /** The class that logs the errors. */
    Class<?> from();

    /** How the expected messages start. */
    String[] value();
}
