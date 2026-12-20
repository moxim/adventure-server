package com.pdg.adventure.support;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.filter.Filter;
import ch.qos.logback.core.spi.FilterReply;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps certain errors of one class out of the appenders of the root logger (the console) until closed, and remembers
 * which of them were logged. Appenders that a test attaches to the class's own logger still get them.
 */
final class MutedErrors implements AutoCloseable {

    private final String loggerName;
    private final List<String> beginnings;
    private final Set<String> logged = ConcurrentHashMap.newKeySet();
    private final List<Appender<ILoggingEvent>> mutedAppenders = new ArrayList<>();
    private final Filter<ILoggingEvent> filter = new Filter<>() {
        @Override
        public FilterReply decide(ILoggingEvent anEvent) {
            return beginningOf(anEvent).isPresent() ? FilterReply.DENY : FilterReply.NEUTRAL;
        }
    };
    private final Appender<ILoggingEvent> recorder = new AppenderBase<>() {
        @Override
        protected void append(ILoggingEvent anEvent) {
            beginningOf(anEvent).ifPresent(logged::add);
        }
    };

    MutedErrors(Class<?> aSource, String... someBeginnings) {
        loggerName = aSource.getName();
        beginnings = List.of(someBeginnings);
        root().iteratorForAppenders().forEachRemaining(mutedAppenders::add);
        mutedAppenders.forEach(appender -> appender.addFilter(filter));
        recorder.start();
        root().addAppender(recorder);
    }

    /** The expected errors that have not been logged. */
    List<String> notLogged() {
        return beginnings.stream().filter(beginning -> !logged.contains(beginning)).toList();
    }

    @Override
    public void close() {
        root().detachAppender(recorder);
        for (Appender<ILoggingEvent> appender : mutedAppenders) {
            List<Filter<ILoggingEvent>> others = appender.getCopyOfAttachedFiltersList();
            others.remove(filter);
            appender.clearAllFilters();
            others.forEach(appender::addFilter);
        }
    }

    private Optional<String> beginningOf(ILoggingEvent anEvent) {
        if (anEvent.getLevel() != Level.ERROR || !anEvent.getLoggerName().equals(loggerName)) {
            return Optional.empty();
        }
        return beginnings.stream().filter(anEvent.getFormattedMessage()::startsWith).findFirst();
    }

    private static Logger root() {
        return (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    }
}
