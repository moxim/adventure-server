package com.pdg.adventure.server.mapping;

import java.util.function.BiFunction;

import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.engine.RunContext;

/** How one type of stored condition becomes a runtime condition of a run. Declared in a {@link ConditionMappingCatalogue}. */
public interface ConditionMapping<D extends PreConditionData> {

    Class<D> dataType();

    PreCondition toCondition(D aData, RunContext aRun);

    static <D extends PreConditionData> ConditionMapping<D> map(Class<D> aType,
                                                                BiFunction<D, RunContext, ? extends PreCondition> aMapping) {
        return new ConditionMapping<>() {
            @Override
            public Class<D> dataType() {
                return aType;
            }

            @Override
            public PreCondition toCondition(D aData, RunContext aRun) {
                return aMapping.apply(aData, aRun);
            }
        };
    }
}
