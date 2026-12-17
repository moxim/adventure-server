package com.pdg.adventure.view.command.condition;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.condition.PreConditionData;

/**
 * Creates the editor component for a condition. Which editor belongs to which condition type is listed in
 * {@link ConditionEditorRegistry}; a new condition type adds its entry there, not here.
 */
public class ConditionEditorFactory {

    @SuppressWarnings("unchecked")
    public static ConditionEditorComponent<PreConditionData> createEditor(PreConditionData data, AdventureData adventureData) {
        ConditionEditorEntry<?> entry = ConditionEditorRegistry.find(data.getClass()).orElseThrow(
                () -> new UnsupportedOperationException(
                        "No editor available for condition type: " + data.getClass().getSimpleName()));

        ConditionEditorComponent<PreConditionData> editor =
                (ConditionEditorComponent<PreConditionData>) (ConditionEditorComponent<?>)
                        ConditionEditorRegistry.createEditor(entry, data, adventureData);
        editor.initialize();
        return editor;
    }
}
