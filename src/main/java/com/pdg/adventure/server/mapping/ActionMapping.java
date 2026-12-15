package com.pdg.adventure.server.mapping;

import java.util.function.BiFunction;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.server.engine.RunContext;

/** How one type of stored action becomes a runtime action of a run. Declared in an {@link ActionMappingCatalogue}. */
public interface ActionMapping<D extends ActionData> {

    Class<D> dataType();

    Action toAction(D aData, RunContext aRun);

    static <D extends ActionData> ActionMapping<D> map(Class<D> aType,
                                                       BiFunction<D, RunContext, ? extends Action> aMapping) {
        return new ActionMapping<>() {
            @Override
            public Class<D> dataType() {
                return aType;
            }

            @Override
            public Action toAction(D aData, RunContext aRun) {
                return aMapping.apply(aData, aRun);
            }
        };
    }
}
