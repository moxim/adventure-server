package com.pdg.adventure.view.command.action;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.view.command.NameResolver;

/**
 * Everything the views know about one action type: its place and text in the picker, the label the "used where?"
 * panels show, how to make a new one, its editor and its one-line form in the command grids.
 * An action for typed commands only is not offered in Workflow I and II, where nothing was typed.
 * <p>
 * Made with {@code of}, which ties the functions to the action type; they fail for data of another type.
 */
public record ActionEditorEntry(Class<? extends ActionData> dataType, int pickerOrder, String label,
                                String description, String usageLabel, Supplier<? extends ActionData> newData,
                                BiFunction<ActionData, AdventureData, ActionEditorComponent<?>> editor,
                                BiFunction<ActionData, NameResolver, String> format,
                                boolean typedCommandOnly) {

    /** An action that is offered everywhere. */
    static <D extends ActionData> ActionEditorEntry of(Class<D> dataType, int pickerOrder, String label,
                                                       String description, String usageLabel, Supplier<D> newData,
                                                       BiFunction<D, AdventureData, ? extends ActionEditorComponent<D>> editor,
                                                       BiFunction<D, NameResolver, String> format) {
        return of(dataType, pickerOrder, label, description, usageLabel, newData, editor, format, false);
    }

    @SuppressWarnings("java:S107") // one parameter for each thing the views know about the type
    static <D extends ActionData> ActionEditorEntry of(Class<D> dataType, int pickerOrder, String label,
                                                       String description, String usageLabel, Supplier<D> newData,
                                                       BiFunction<D, AdventureData, ? extends ActionEditorComponent<D>> editor,
                                                       BiFunction<D, NameResolver, String> format,
                                                       boolean typedCommandOnly) {
        return new ActionEditorEntry(dataType, pickerOrder, label, description, usageLabel, newData,
                                     (data, adventure) -> editor.apply(dataType.cast(data), adventure),
                                     (data, names) -> format.apply(dataType.cast(data), names), typedCommandOnly);
    }
}
