package com.pdg.adventure.server.mapping;

import java.util.List;

/** A Spring bean declaring condition mappings; {@link ConditionMappingRegistry} collects all of them. */
public interface ConditionMappingCatalogue {
    List<ConditionMapping<?>> mappings();
}
