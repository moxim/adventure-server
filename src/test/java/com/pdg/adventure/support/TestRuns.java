package com.pdg.adventure.support;

import java.util.Map;

import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.storage.message.MessagesHolder;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** Run contexts for tests: fresh parts, no system-message overrides. */
public final class TestRuns {

    private TestRuns() {
    }

    public static RunContext empty() {
        return with(new World());
    }

    public static RunContext with(World aWorld) {
        return new RunContext(aWorld, new GameContext(), new Vocabulary(), new VariableProvider(),
                              new MessagesHolder(), Map.of());
    }
}
