package com.pdg.adventure.server.mapping;

import java.util.function.BiFunction;

import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.engine.RunContext;

/**
 * How one type of stored condition becomes a runtime condition of a run. Declared in a {@link ConditionMappingCatalogue}
 * with {@link #map}, which ties the function to the type.
 */
public record ConditionMapping(Class<? extends PreConditionData> dataType,
                                BiFunction<PreConditionData, RunContext, PreCondition> mapper) {

    public static <D extends PreConditionData> ConditionMapping map(Class<D> aType,
                                                                   BiFunction<D, RunContext, ? extends PreCondition> aMapping) {
        return new ConditionMapping(aType, (data, run) -> aMapping.apply(aType.cast(data), run));
    }

    /** The runtime condition for {@code aData}, which must be of this mapping's type. */
    public PreCondition toCondition(PreConditionData aData, RunContext aRun) {
        return mapper.apply(aData, aRun);
    }
}
