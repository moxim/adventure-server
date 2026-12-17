package com.pdg.adventure.view.command.action;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.ActionData;

/**
 * Creates the editor component for an action. Which editor belongs to which action type is listed in
 * {@link ActionEditorRegistry}; a new action type adds its entry there, not here.
 */
public class ActionEditorFactory {

    /**
     * Create an editor component for the given action data.
     * The editor is fully initialized and ready to use.
     *
     * @param actionData    the action data to edit
     * @param adventureData the adventure data (needed for context like locations, items, etc.)
     * @return the appropriate editor component, fully initialized
     * @throws UnsupportedOperationException if no editor is available for the action type
     */
    @SuppressWarnings("unchecked")
    public static ActionEditorComponent<ActionData> createEditor(ActionData actionData, AdventureData adventureData) {
        ActionEditorEntry<?> entry = ActionEditorRegistry.find(actionData.getClass()).orElseThrow(
                () -> new UnsupportedOperationException(
                        "No editor available for action type: " + actionData.getClass().getSimpleName()));

        ActionEditorComponent<ActionData> editor =
                (ActionEditorComponent<ActionData>) (ActionEditorComponent<?>) ActionEditorRegistry.createEditor(
                        entry, actionData, adventureData);

        // Initialize the UI after construction (all fields are now set)
        editor.initialize();
        return editor;
    }
}
