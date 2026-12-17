package com.pdg.adventure.server.engine;

import java.util.Map;

import com.pdg.adventure.server.storage.message.MessagesHolder;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/**
 * Everything one run of an adventure owns: its world, the game state ({@link GameContext}, one part until it is
 * split), the vocabulary, the variables, the messages and the run's system-message overrides. A plain object made
 * per run, so two runs never share state; mapping takes it as a parameter.
 */
public final class RunContext {

    private final World world;
    private final GameContext game;
    private final Vocabulary vocabulary;
    private final VariableProvider variables;
    private final MessagesHolder messages;
    private final Map<String, String> systemMessageOverrides;

    public RunContext(World aWorld, GameContext aGame, Vocabulary aVocabulary, VariableProvider aVariables,
                      MessagesHolder aMessages, Map<String, String> aSystemMessageOverrides) {
        world = aWorld;
        game = aGame;
        vocabulary = aVocabulary;
        variables = aVariables;
        messages = aMessages;
        systemMessageOverrides = Map.copyOf(aSystemMessageOverrides);
    }

    public World world() {
        return world;
    }

    public GameContext game() {
        return game;
    }

    public Vocabulary vocabulary() {
        return vocabulary;
    }

    public VariableProvider variables() {
        return variables;
    }

    public MessagesHolder messages() {
        return messages;
    }

    public Map<String, String> systemMessageOverrides() {
        return systemMessageOverrides;
    }
}
