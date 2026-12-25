package com.pdg.adventure.server.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.exception.QuitException;

/**
 * The texts of several commands run one after the other, each on a line of its own. Run the commands through
 * {@link #run}, or the texts collected so far are lost when one of them ends the game.
 */
public final class CollectedTexts {

    private final List<String> texts = new ArrayList<>();

    /** Runs something that may end the game; if it does, the texts collected so far go along. */
    public ExecutionResult run(Supplier<ExecutionResult> aRun) {
        try {
            return aRun.get();
        } catch (QuitException quit) {
            throw quit.after(joined(), System.lineSeparator());
        }
    }

    /** Adds a text; null and blank ones say nothing and are left out. */
    public void add(String aText) {
        if (aText != null && !aText.isBlank()) {
            texts.add(aText);
        }
    }

    public String joined() {
        return String.join(System.lineSeparator(), texts);
    }
}
