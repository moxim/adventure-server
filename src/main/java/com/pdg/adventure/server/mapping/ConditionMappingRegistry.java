package com.pdg.adventure.server.mapping;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.condition.NotCondition;
import com.pdg.adventure.server.engine.RunContext;

/**
 * Maps stored conditions to runtime conditions of a run, by the stored type. The mappings come from every
 * {@link ConditionMappingCatalogue}; a type mapped twice is refused at startup. A Not condition wraps the mapping of
 * the condition it holds, so it needs no mapping of its own.
 */
@Component
public class ConditionMappingRegistry {

    private final Map<Class<?>, ConditionMapping<?>> byType = new HashMap<>();

    public ConditionMappingRegistry(List<ConditionMappingCatalogue> aCatalogues) {
        for (ConditionMappingCatalogue catalogue : aCatalogues) {
            for (ConditionMapping<?> mapping : catalogue.mappings()) {
                if (isMapped(mapping.dataType())) {
                    throw new IllegalStateException("Condition type mapped twice: " + mapping.dataType().getName());
                }
                byType.put(mapping.dataType(), mapping);
            }
        }
    }

    /** Whether {@link #toCondition} can map data of {@code aType}; a Not condition always can be. */
    public final boolean isMapped(Class<?> aType) {
        return aType == NotConditionData.class || byType.containsKey(aType);
    }

    /** The runtime condition for {@code aData} in {@code aRun}; it carries the data's id. */
    @SuppressWarnings("unchecked")
    public PreCondition toCondition(PreConditionData aData, RunContext aRun) {
        PreCondition condition;
        if (aData instanceof NotConditionData not) {
            condition = new NotCondition(toCondition(not.getPreCondition(), aRun));
        } else {
            ConditionMapping<PreConditionData> mapping = (ConditionMapping<PreConditionData>) byType.get(aData.getClass());
            if (mapping == null) {
                throw new IllegalStateException("No mapping for condition type: " + aData.getClass().getName());
            }
            condition = mapping.toCondition(aData, aRun);
        }
        condition.setId(aData.getId());
        return condition;
    }
}
