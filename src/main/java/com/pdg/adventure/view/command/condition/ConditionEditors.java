package com.pdg.adventure.view.command.condition;

import java.util.List;

import static com.pdg.adventure.view.command.NameResolver.num;
import static com.pdg.adventure.view.command.NameResolver.txt;

import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.model.condition.TimeoutConditionData;
import com.pdg.adventure.model.condition.WornConditionData;

/** The editor entries of all conditions an author can add, for {@link ConditionEditorRegistry}. */
final class ConditionEditors {

    private ConditionEditors() {
    }

    static List<ConditionEditorEntry<?>> entries() {
        return List.of(
                new ConditionEditorEntry<>(Adjective2ConditionData.class, 0, "Adjective 2 (matches typed second adjective)", "Adjective2 Condition", false,
                        Adjective2ConditionData::new, Adjective2ConditionEditor::new,
                        (d, n) -> "ADJECTIVE2 =? " + txt(d.getAdjective2Text())),
                new ConditionEditorEntry<>(AdverbConditionData.class, 1, "Adverb (matches typed adverb)", "Adverb Condition", false,
                        AdverbConditionData::new, AdverbConditionEditor::new,
                        (d, n) -> "ADVERB =? " + txt(d.getAdverbText())),
                new ConditionEditorEntry<>(CarriedConditionData.class, 2, "Carried (item in inventory)", "Carried Condition", false,
                        CarriedConditionData::new, CarriedConditionEditor::new,
                        (d, n) -> "CARRIED " + n.itemName(d.isTypedItem(), d.getThingId())),
                new ConditionEditorEntry<>(ChanceConditionData.class, 3, "Chance (1-100)", "Chance Condition", false,
                        ChanceConditionData::new, (d, adventure) -> new ChanceConditionEditor(d),
                        (d, n) -> "CHANCE <? " + num(d.getValue())),
                new ConditionEditorEntry<>(ClickedConditionData.class, 4, "Clicked (matches a click on the picture)", "Clicked Condition", true,
                        ClickedConditionData::new, (d, adventure) -> new ClickedConditionEditor(d),
                        (d, n) -> "CLICKED " + num(d.getX0()) + ", " + num(d.getY0()) + ", " + num(d.getX1()) + ", "
                                  + num(d.getY1())),
                new ConditionEditorEntry<>(EqualsConditionData.class, 5, "Equals (variable = value)", "Equals Condition", false,
                        EqualsConditionData::new, EqualsConditionEditor::new,
                        (d, n) -> "VAR " + txt(d.getVariableName()) + " =? " + num(d.getValue())),
                new ConditionEditorEntry<>(GreaterThanConditionData.class, 6, "Greater Than (variable > value)", "Greater Than Condition", false,
                        GreaterThanConditionData::new, GreaterThanConditionEditor::new,
                        (d, n) -> "VAR " + txt(d.getVariableName()) + " >? " + num(d.getValue())),
                new ConditionEditorEntry<>(HereConditionData.class, 7, "Here (item at current location)", "Here Condition", false,
                        HereConditionData::new, HereConditionEditor::new,
                        (d, n) -> "HERE " + n.itemName(d.isTypedItem(), d.getThingId())),
                new ConditionEditorEntry<>(ItemAtConditionData.class, 8, "Item At (item + location)", "Item At Condition", false,
                        ItemAtConditionData::new, ItemAtConditionEditor::new,
                        (d, n) -> "ITEM " + n.name(d.getThingId()) + " AT " + n.name(d.getLocationId())),
                new ConditionEditorEntry<>(LessThanConditionData.class, 9, "Less Than (variable < value)", "Less Than Condition", false,
                        LessThanConditionData::new, LessThanConditionEditor::new,
                        (d, n) -> "VAR " + txt(d.getVariableName()) + " <? " + num(d.getValue())),
                new ConditionEditorEntry<>(Noun2ConditionData.class, 10, "Noun 2 (matches typed second noun)", "Noun2 Condition", false,
                        Noun2ConditionData::new, Noun2ConditionEditor::new,
                        (d, n) -> "NOUN2 =? " + txt(d.getNoun2Text())),
                new ConditionEditorEntry<>(PlayerAtConditionData.class, 11, "Player At (location)", "Player At Condition", false,
                        PlayerAtConditionData::new, PlayerAtConditionEditor::new,
                        (d, n) -> "PLAYER AT " + n.name(d.getLocationId())),
                new ConditionEditorEntry<>(PrepositionConditionData.class, 12, "Preposition (matches typed preposition)", "Preposition Condition", false,
                        PrepositionConditionData::new, PrepositionConditionEditor::new,
                        (d, n) -> "PREPOSITION =? " + txt(d.getPrepositionText())),
                new ConditionEditorEntry<>(SameConditionData.class, 13, "Same (variable = variable)", "Same Condition", false,
                        SameConditionData::new, SameConditionEditor::new,
                        (d, n) -> "VAR " + txt(d.getFirstVariableName()) + " =? " + txt(d.getSecondVariableName())),
                new ConditionEditorEntry<>(TimeoutConditionData.class, 14, "Timeout (the player did nothing in time)", "Timeout Condition", true,
                        TimeoutConditionData::new, (d, adventure) -> new TimeoutConditionEditor(d),
                        (_, _) -> "TIMEOUT"),
                new ConditionEditorEntry<>(WornConditionData.class, 15, "Worn (item being worn)", "Worn Condition", false,
                        WornConditionData::new, WornConditionEditor::new,
                        (d, n) -> "WORN " + n.itemName(d.isTypedItem(), d.getThingId())));
    }
}
