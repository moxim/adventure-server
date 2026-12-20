package com.pdg.adventure.support;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MutedErrorsTest {

    private static final org.slf4j.Logger SOURCE = LoggerFactory.getLogger(MutedErrorsTest.class);
    private static final org.slf4j.Logger OTHER = LoggerFactory.getLogger("some.other.Source");

    /** Stands in for the real console, which is detached so that these tests print nothing. */
    private final ListAppender<ILoggingEvent> console = new ListAppender<>();
    private final List<Appender<ILoggingEvent>> realAppenders = new ArrayList<>();

    @BeforeEach
    void replaceTheConsole() {
        root().iteratorForAppenders().forEachRemaining(realAppenders::add);
        realAppenders.forEach(root()::detachAppender);
        console.start();
        root().addAppender(console);
    }

    @AfterEach
    void bringBackTheConsole() {
        root().detachAppender(console);
        realAppenders.forEach(root()::addAppender);
    }

    @Test
    void anExpectedError_isRememberedButNotShown() {
        try (MutedErrors muted = new MutedErrors(MutedErrorsTest.class, "Could not save")) {
            assertThat(muted.notLogged()).containsExactly("Could not save");

            SOURCE.error("Could not save {}", "the note", new IllegalStateException("boom"));

            assertThat(muted.notLogged()).isEmpty();
        }
        assertThat(console.list).isEmpty();
    }

    @Test
    void everythingElse_isShown() {
        try (MutedErrors muted = new MutedErrors(MutedErrorsTest.class, "(expected)")) {
            SOURCE.error("(test) another message");
            SOURCE.warn("(expected) but only a warning");
            OTHER.error("(expected) but from another class");

            assertThat(muted.notLogged()).containsExactly("(expected)");
        }
        assertThat(console.list).hasSize(3);
    }

    @Test
    void onceClosed_theErrorIsShownAgain() {
        new MutedErrors(MutedErrorsTest.class, "(expected)").close();

        SOURCE.error("(expected) and shown, because nothing is muted any more");

        assertThat(console.list).hasSize(1);
    }

    private static Logger root() {
        return (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    }
}
