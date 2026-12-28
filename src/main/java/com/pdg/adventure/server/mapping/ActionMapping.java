package com.pdg.adventure.server.mapping;

import java.util.function.BiFunction;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.server.engine.RunContext;

/**
 * How one type of stored action becomes a runtime action of a run. Declared in an {@link ActionMappingCatalogue}
 * with {@link #map}, which ties the function to the type.
 */
public record ActionMapping(Class<? extends ActionData> dataType,
                             BiFunction<ActionData, RunContext, Action> mapper) {

    public static <D extends ActionData> ActionMapping map(Class<D> aType,
                                                          BiFunction<D, RunContext, ? extends Action> aMapping) {
        return new ActionMapping(aType, (data, run) -> aMapping.apply(aType.cast(data), run));
    }

    /** The runtime action for {@code aData}, which must be of this mapping's type. */
    public Action toAction(ActionData aData, RunContext aRun) {
        return mapper.apply(aData, aRun);
    }
}
