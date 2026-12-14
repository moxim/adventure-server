package com.pdg.adventure.view.command;

import java.util.List;
import java.util.Locale;

import static com.pdg.adventure.view.command.NameResolver.num;
import static com.pdg.adventure.view.command.NameResolver.txt;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.view.command.action.ActionEditorRegistry;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.model.condition.WornConditionData;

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
        return switch (c) {
            case null -> "?";
            case NotConditionData not -> "NOT_" + formatCondition(not.getPreCondition());
            case HereConditionData here -> "HERE " + names.itemName(here.isTypedItem(), here.getThingId());
            case CarriedConditionData carried -> "CARRIED " + names.itemName(carried.isTypedItem(), carried.getThingId());
            case WornConditionData worn -> "WORN " + names.itemName(worn.isTypedItem(), worn.getThingId());
            case PlayerAtConditionData playerAt -> "PLAYER AT " + names.name(playerAt.getLocationId());
            case ItemAtConditionData itemAt -> "ITEM " + names.name(itemAt.getThingId()) + " AT " + names.name(itemAt.getLocationId());
            case EqualsConditionData eq -> "VAR " + txt(eq.getVariableName()) + " =? " + num(eq.getValue());
            case GreaterThanConditionData gt -> "VAR " + txt(gt.getVariableName()) + " >? " + num(gt.getValue());
            case LessThanConditionData lt -> "VAR " + txt(lt.getVariableName()) + " <? " + num(lt.getValue());
            case SameConditionData same -> "VAR " + txt(same.getFirstVariableName()) + " =? " + txt(same.getSecondVariableName());
            case ClickedConditionData clicked -> "CLICKED " + num(clicked.getX()) + ", " + num(clicked.getY());
            case ChanceConditionData chance -> "CHANCE <? " + num(chance.getValue());
            case PrepositionConditionData preposition -> "PREPOSITION =? " + txt(preposition.getPrepositionText());
            case AdverbConditionData adverb -> "ADVERB =? " + txt(adverb.getAdverbText());
            case Noun2ConditionData noun2 -> "NOUN2 =? " + txt(noun2.getNoun2Text());
            case Adjective2ConditionData adjective2 -> "ADJECTIVE2 =? " + txt(adjective2.getAdjective2Text());
            default -> c.getPreconditionName().replace("ConditionData", "").toUpperCase(Locale.ROOT);
        };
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
