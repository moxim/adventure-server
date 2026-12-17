package com.pdg.adventure.support;

import java.util.Map;

import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.storage.message.MessagesHolder;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** Run contexts for tests: fresh parts, no system-message overrides unless given. */
public final class TestRuns {

    private TestRuns() {
    }

    public static RunContext empty() {
        return with(new World());
    }

    public static RunContext with(World aWorld) {
        return with(aWorld, new GameContext());
    }

    public static RunContext with(World aWorld, GameContext aGameContext) {
        return with(aWorld, aGameContext, new VariableProvider());
    }

    public static RunContext with(World aWorld, GameContext aGameContext, VariableProvider aVariables) {
        return with(aWorld, aGameContext, aVariables, Map.of());
    }

    public static RunContext with(World aWorld, GameContext aGameContext, VariableProvider aVariables,
                                  Map<String, String> someOverrides) {
        return new RunContext(aWorld, aGameContext, new Vocabulary(), aVariables, new MessagesHolder(), someOverrides);
    }
}
