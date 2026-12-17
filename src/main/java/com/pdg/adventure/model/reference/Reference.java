package com.pdg.adventure.model.reference;

import java.util.Arrays;
import java.util.List;

/**
 * Something an action or condition points at: an item, a location, a variable, a message, ... . The key is an id,
 * a variable name, or a word's text (word conditions store text, not ids).
 */
public record Reference(Kind kind, String key) {

    public enum Kind {
        ITEM,
        /** An item or a location in a holding role. */
        CONTAINER,
        LOCATION, VARIABLE, MESSAGE, PICTURE, SOUND, SUB_WORKFLOW, NOUN, ADJECTIVE, PREPOSITION, ADVERB
    }

    /** The given references, without those whose key is not set. */
    public static List<Reference> of(Reference... someReferences) {
        return Arrays.stream(someReferences).filter(r -> r.key() != null && !r.key().isBlank()).toList();
    }
}
