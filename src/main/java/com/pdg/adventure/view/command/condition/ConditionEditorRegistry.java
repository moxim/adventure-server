package com.pdg.adventure.view.command.condition;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.view.command.NameResolver;

/**
 * The one place that lists the condition types the builder offers: picker, editor and command-grid text come from
 * here. Not has no entry: it wraps another condition and is formatted here as {@code NOT_} and the wrapped one.
 * {@code ConditionEditorRegistryTest} fails for a condition type without an entry.
 */
public final class ConditionEditorRegistry {

    private static final List<ConditionEditorEntry<?>> ALL =
            ConditionEditors.entries().stream()
                            .sorted(Comparator.comparingInt(ConditionEditorEntry::pickerOrder))
                            .toList();

    private static final Map<Class<? extends PreConditionData>, ConditionEditorEntry<?>> BY_TYPE = index(ALL);

    private ConditionEditorRegistry() {
    }

    private static Map<Class<? extends PreConditionData>, ConditionEditorEntry<?>> index(
            List<ConditionEditorEntry<?>> someEntries) {
        Map<Class<? extends PreConditionData>, ConditionEditorEntry<?>> byType = new HashMap<>();
        for (ConditionEditorEntry<?> entry : someEntries) {
            if (byType.put(entry.dataType(), entry) != null) {
                throw new IllegalStateException("Two editor entries for " + entry.dataType().getSimpleName());
            }
        }
        return Map.copyOf(byType);
    }

    public static Optional<ConditionEditorEntry<?>> find(Class<? extends PreConditionData> aType) {
        return Optional.ofNullable(BY_TYPE.get(aType));
    }

    /** All entries, in picker order. */
    public static List<ConditionEditorEntry<?>> all() {
        return ALL;
    }

    /** The entries a picker offers: Clicked and Timeout only for Workflow II and the sub-workflows it may call. */
    public static List<ConditionEditorEntry<?>> available(boolean forWorkflowTwo) {
        return forWorkflowTwo ? ALL : ALL.stream().filter(entry -> !entry.workflowTwoOnly()).toList();
    }

    /** The condition as one line for the command grids, e.g. {@code NOT_HERE dragon}. */
    public static String format(PreConditionData aCondition, NameResolver someNames) {
        return switch (aCondition) {
            case null -> "?";
            case NotConditionData not -> "NOT_" + format(not.getPreCondition(), someNames);
            default -> find(aCondition.getClass())
                    .map(entry -> formatWith(entry, aCondition, someNames))
                    .orElseGet(() -> aCondition.getPreconditionName().replace("ConditionData", "")
                                               .toUpperCase(Locale.ROOT));
        };
    }

    /** The type as the "used where?" panels name it, e.g. {@code Item At Condition}. */
    public static String usageLabel(PreConditionData aCondition) {
        return find(aCondition.getClass()).map(ConditionEditorEntry::usageLabel)
                                          .orElseGet(aCondition::getPreconditionName);
    }

    static <D extends PreConditionData> ConditionEditorComponent<D> createEditor(ConditionEditorEntry<D> anEntry,
                                                                                 PreConditionData aCondition,
                                                                                 AdventureData anAdventure) {
        return anEntry.editor().apply(anEntry.dataType().cast(aCondition), anAdventure);
    }

    private static <D extends PreConditionData> String formatWith(ConditionEditorEntry<D> anEntry,
                                                                  PreConditionData aCondition,
                                                                  NameResolver someNames) {
        return anEntry.format().apply(anEntry.dataType().cast(aCondition), someNames);
    }
}
