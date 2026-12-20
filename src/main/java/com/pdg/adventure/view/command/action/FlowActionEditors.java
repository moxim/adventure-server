package com.pdg.adventure.view.command.action;

import java.util.List;

import static com.pdg.adventure.view.command.NameResolver.num;

import com.pdg.adventure.model.action.BreakActionData;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.model.action.LoadGameActionData;
import com.pdg.adventure.model.action.LookActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.model.action.SaveGameActionData;
import com.pdg.adventure.model.action.SpeakActionData;
import com.pdg.adventure.model.action.TimeActionData;

/** Actions that move the player or steer the game and the run of a table. Editor entries for {@link ActionEditorRegistry}. */
final class FlowActionEditors {

    private FlowActionEditors() {
    }

    static List<ActionEditorEntry<?>> entries() {
        return List.of(
                new ActionEditorEntry<>(MovePlayerActionData.class, 26, "Move Player",
                        "Move the player to a different location",
                        "Move Action", MovePlayerActionData::new, MovePlayerActionEditor::new,
                        (d, n) -> "MOVE PLAYER TO " + n.name(d.getLocationId())),
                new ActionEditorEntry<>(LookActionData.class, 23, "Look",
                        "Describe the player's current location, with its picture",
                        "Look Action", LookActionData::new, (d, adventure) -> new LookActionEditor(d),
                        (_, _) -> "LOOK"),
                new ActionEditorEntry<>(QuitActionData.class, 34, "Quit",
                        "Terminate the game",
                        "Quit Action", QuitActionData::new, (d, adventure) -> new QuitActionEditor(d),
                        (_, _) -> "QUIT"),
                new ActionEditorEntry<>(BreakActionData.class, 6, "Break",
                        "Stop processing this command chain; other chains are unaffected",
                        "Break Action", BreakActionData::new, (d, adventure) -> new BreakActionEditor(d),
                        (_, _) -> "BREAK"),
                new ActionEditorEntry<>(ExitActionData.class, 17, "Exit",
                        "Leave this table; no further entries run",
                        "Exit Action", ExitActionData::new, (d, adventure) -> new ExitActionEditor(d),
                        (_, _) -> "EXIT"),
                new ActionEditorEntry<>(CallActionData.class, 7, "Call",
                        "Run a sub-workflow, then carry on",
                        "Call Action", CallActionData::new, CallActionEditor::new,
                        (d, n) -> "CALL " + n.subWorkflow(d.getSubWorkflowId())),
                new ActionEditorEntry<>(SaveGameActionData.class, 37, "Save Game",
                        "Save the running game into one of the player's 10 slots",
                        "Save Game Action", SaveGameActionData::new, (d, adventure) -> new SaveGameActionEditor(d),
                        (_, _) -> "SAVE"),
                new ActionEditorEntry<>(LoadGameActionData.class, 22, "Load Game",
                        "List the player's saved games, or restore the one in the typed slot",
                        "Load Game Action", LoadGameActionData::new, (d, adventure) -> new LoadGameActionEditor(d),
                        (_, _) -> "LOAD"),
                new ActionEditorEntry<>(SpeakActionData.class, 39, "Speak",
                        "Gives the quoted words to the named character as orders",
                        "Speak Action", SpeakActionData::new, (d, adventure) -> new SpeakActionEditor(d),
                        (_, _) -> "SPEAK"),
                new ActionEditorEntry<>(TimeActionData.class, 43, "Time",
                        "Run Workflow II again when the player does nothing for some seconds; 0 switches it off",
                        "Time Action", TimeActionData::new, (d, adventure) -> new TimeActionEditor(d),
                        (d, n) -> "TIME " + num(d.getSeconds()) + (d.isOnlyWhileNothingTyped() ? " (nothing typed)" : "")));
    }
}
