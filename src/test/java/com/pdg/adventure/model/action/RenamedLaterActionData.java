package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

/**
 * Test fixture: an action class renamed after its alias was released, so the alias no longer follows the class name.
 * Abstract, so the classpath scans for concrete action types (registries, {@code TypeAliasTest}) leave it out.
 */
@TypeAlias("action.NamedFirst")
public abstract class RenamedLaterActionData extends ActionData {
}
