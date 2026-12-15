package com.pdg.adventure.server.mapping;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Ided;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.server.engine.RunContext;

/**
 * Maps stored actions to runtime actions of a run, by the stored type. The mappings come from every
 * {@link ActionMappingCatalogue}; a type mapped twice is refused at startup.
 */
@Component
public class ActionMappingRegistry {

    private final Map<Class<?>, ActionMapping<?>> byType = new HashMap<>();

    public ActionMappingRegistry(List<ActionMappingCatalogue> aCatalogues) {
        for (ActionMappingCatalogue catalogue : aCatalogues) {
            for (ActionMapping<?> mapping : catalogue.mappings()) {
                if (byType.putIfAbsent(mapping.dataType(), mapping) != null) {
                    throw new IllegalStateException("Action type mapped twice: " + mapping.dataType().getName());
                }
            }
        }
    }

    public Optional<ActionMapping<?>> forType(Class<? extends ActionData> aType) {
        return Optional.ofNullable(byType.get(aType));
    }

    /** The runtime action for {@code aData} in {@code aRun}; it carries the data's id. */
    @SuppressWarnings("unchecked")
    public Action toAction(ActionData aData, RunContext aRun) {
        ActionMapping<ActionData> mapping = (ActionMapping<ActionData>) byType.get(aData.getClass());
        if (mapping == null) {
            throw new IllegalStateException("No mapping for action type: " + aData.getClass().getName());
        }
        Action action = mapping.toAction(aData, aRun);
        if (action instanceof Ided ided) {
            ided.setId(aData.getId());
        }
        return action;
    }
}
