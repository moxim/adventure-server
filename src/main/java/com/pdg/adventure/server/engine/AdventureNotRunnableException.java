package com.pdg.adventure.server.engine;

/** An adventure that cannot be started: unknown, or without any location to start in. */
public class AdventureNotRunnableException extends RuntimeException {

    public AdventureNotRunnableException(String anAdventureId) {
        super("Adventure '%s' could not be loaded to run — check it has at least one location.".formatted(anAdventureId));
    }
}
