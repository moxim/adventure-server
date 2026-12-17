package com.pdg.adventure.server.mapping;

import java.util.List;

/** A Spring bean declaring the action mappings of one area; {@link ActionMappingRegistry} collects all of them. */
public interface ActionMappingCatalogue {
    List<ActionMapping<?>> mappings();
}
