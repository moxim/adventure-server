package com.pdg.adventure.api;

public interface Describable extends Ided {
    String getAdjective();

    String getNoun();

    /** The adjective to show the player; {@link #getAdjective} is the root word that is compared with typed ones. */
    default String getShownAdjective() {
        return getAdjective();
    }

    /** The noun to show the player; {@link #getNoun} is the root word that is compared with typed ones. */
    default String getShownNoun() {
        return getNoun();
    }

    String getBasicDescription();
    default String getStrippedBasicDescription() {
        return getBasicDescription();
    }
    String getEnrichedBasicDescription();

    String getShortDescription();
    default String getStrippedShortDescription() {
        return getShortDescription();
    }
    String getEnrichedShortDescription();

    String getLongDescription();
}
