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
 */
public record ActionEditorEntry<D extends ActionData>(Class<D> dataType, int pickerOrder, String label,
                                                      String description, String usageLabel, Supplier<D> newData,
                                                      BiFunction<D, AdventureData, ? extends ActionEditorComponent<D>> editor,
                                                      BiFunction<D, NameResolver, String> format,
                                                      boolean typedCommandOnly) {

    /** An action that is offered everywhere. */
    public ActionEditorEntry(Class<D> dataType, int pickerOrder, String label, String description, String usageLabel,
                             Supplier<D> newData,
                             BiFunction<D, AdventureData, ? extends ActionEditorComponent<D>> editor,
                             BiFunction<D, NameResolver, String> format) {
        this(dataType, pickerOrder, label, description, usageLabel, newData, editor, format, false);
    }
}
