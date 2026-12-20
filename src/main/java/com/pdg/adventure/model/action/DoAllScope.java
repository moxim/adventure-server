package com.pdg.adventure.model.action;

/** Which items a Do All action repeats the typed command for; all others it passes over without a word. */
public enum DoAllScope {
    /** Items lying where the actor is that can be picked up. */
    HERE,
    /** Items the actor carries and does not wear. */
    DROPPABLE,
    /** Items the actor carries that can be worn and are not. */
    WEARABLE,
    /** Items the actor wears. */
    WORN,
    /** Items in a certain place, or held by a certain item, that can be picked up. */
    INSIDE
}
