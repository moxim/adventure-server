package com.pdg.adventure.view.command.action;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.view.command.NameResolver;

/**
 * The one place that lists the action types the builder offers: picker, editor and command-grid text come from
 * here. A new action type adds one entry to the catalogue it belongs to; {@code ActionEditorRegistryTest} fails
 * for a type without one.
 */
public final class ActionEditorRegistry {

    private static final List<ActionEditorEntry<?>> ALL =
            Stream.of(ItemActionEditors.entries(), VariableActionEditors.entries(), MediaActionEditors.entries(),
                      FlowActionEditors.entries())
                  .flatMap(List::stream)
                  .sorted(Comparator.comparingInt(ActionEditorEntry::pickerOrder))
                  .toList();

    private static final Map<Class<? extends ActionData>, ActionEditorEntry<?>> BY_TYPE = index(ALL);

    private ActionEditorRegistry() {
    }

    private static Map<Class<? extends ActionData>, ActionEditorEntry<?>> index(List<ActionEditorEntry<?>> someEntries) {
        Map<Class<? extends ActionData>, ActionEditorEntry<?>> byType = new HashMap<>();
        for (ActionEditorEntry<?> entry : someEntries) {
            if (byType.put(entry.dataType(), entry) != null) {
                throw new IllegalStateException("Two editor entries for " + entry.dataType().getSimpleName());
            }
        }
        return Map.copyOf(byType);
    }

    public static Optional<ActionEditorEntry<?>> find(Class<? extends ActionData> aType) {
        return Optional.ofNullable(BY_TYPE.get(aType));
    }

    /** All entries, in picker order. */
    public static List<ActionEditorEntry<?>> all() {
        return ALL;
    }

    /**
     * The entries an action list offers, in picker order.
     *
     * @param isForTypedCommand whether the list answers something the player typed; false for Workflow I and II
     */
    public static List<ActionEditorEntry<?>> available(boolean isForTypedCommand) {
        return isForTypedCommand ? ALL : ALL.stream().filter(entry -> !entry.typedCommandOnly()).toList();
    }

    /** The action as one line for the command grids, e.g. {@code MOVE apple TO pocket}. */
    public static String format(ActionData anAction, NameResolver someNames) {
        if (anAction == null) {
            return "?";
        }
        return find(anAction.getClass()).map(entry -> formatWith(entry, anAction, someNames))
                                        .orElseGet(() -> anAction.getActionName().replace("ActionData", "")
                                                                 .toUpperCase(Locale.ROOT));
    }

    /** The type as the "used where?" panels name it, e.g. {@code Move Item Action}. */
    public static String usageLabel(ActionData anAction) {
        return find(anAction.getClass()).map(ActionEditorEntry::usageLabel).orElseGet(anAction::getActionName);
    }

    static <D extends ActionData> ActionEditorComponent<D> createEditor(ActionEditorEntry<D> anEntry,
                                                                        ActionData anAction,
                                                                        AdventureData anAdventure) {
        return anEntry.editor().apply(anEntry.dataType().cast(anAction), anAdventure);
    }

    private static <D extends ActionData> String formatWith(ActionEditorEntry<D> anEntry, ActionData anAction,
                                                            NameResolver someNames) {
        return anEntry.format().apply(anEntry.dataType().cast(anAction), someNames);
    }
}
