package com.pdg.adventure.view.command;

import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.view.command.action.ActionEditorRegistry;
import com.pdg.adventure.view.command.condition.ConditionEditorRegistry;

/**
 * Renders preconditions and actions to compact, single-line text for the command grids: the
 * commands listing ({@link CommandGrid}) and the Command Chain grid of the {@link CommandEditorView}
 * (e.g. "NOT_HERE dragon", "VAR score >? 3", "SETVAR b_fill = 1", "MOVE apple TO pocket"). Each
 * precondition and each action is one line; the grids stack them in a cell. Pure: depends only on
 * the supplied AdventureData for id -> display-name resolution. No Vaadin UI, so it is
 * unit-testable in isolation.
 */
public class PreconditionActionFormatter {
    private final NameResolver names;

    public PreconditionActionFormatter(AdventureData adventureData) {
        names = new NameResolver(adventureData);
    }

    public List<String> formatConditions(List<PreConditionData> conditions) {
        if (conditions == null) {
            return List.of();
        }
        return conditions.stream().map(this::formatCondition).toList();
    }

    public String formatCondition(PreConditionData c) {
        return ConditionEditorRegistry.format(c, names);
    }

    public List<String> formatActions(List<ActionData> actions) {
        if (actions == null) {
            return List.of();
        }
        return actions.stream().map(this::formatAction).toList();
    }

    /** Names an entry that has no words by what it does, e.g. {@code (no words): MESSAGE greeting, EXIT}. */
    public String formatEntryWithoutWords(List<ActionData> actions) {
        List<String> lines = formatActions(actions);
        return lines.isEmpty() ? "(no words)" : "(no words): " + String.join(", ", lines);
    }

    public String formatAction(ActionData a) {
        return ActionEditorRegistry.format(a, names);
    }
}
