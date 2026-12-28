package com.pdg.adventure.view.command.condition;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.view.command.NameResolver;

/**
 * Everything the views know about one condition type: its place and text in the picker, whether only Workflow II
 * (and the sub-workflows it calls) offers it, the label the "used where?" panels show, how to make a new one, its
 * editor and its one-line form in the command grids.
 * <p>
 * Made with {@link #of}, which ties the functions to the condition type; they fail for data of another type.
 */
public record ConditionEditorEntry(Class<? extends PreConditionData> dataType, int pickerOrder, String label,
                                   String usageLabel, boolean workflowTwoOnly,
                                   Supplier<? extends PreConditionData> newData,
                                   BiFunction<PreConditionData, AdventureData, ConditionEditorComponent<?>> editor,
                                   BiFunction<PreConditionData, NameResolver, String> format) {

    @SuppressWarnings("java:S107") // one parameter for each thing the views know about the type
    static <D extends PreConditionData> ConditionEditorEntry of(Class<D> dataType, int pickerOrder, String label,
                                                                String usageLabel, boolean workflowTwoOnly,
                                                                Supplier<D> newData,
                                                                BiFunction<D, AdventureData, ? extends ConditionEditorComponent<D>> editor,
                                                                BiFunction<D, NameResolver, String> format) {
        return new ConditionEditorEntry(dataType, pickerOrder, label, usageLabel, workflowTwoOnly, newData,
                                        (data, adventure) -> editor.apply(dataType.cast(data), adventure),
                                        (data, names) -> format.apply(dataType.cast(data), names));
    }
}
