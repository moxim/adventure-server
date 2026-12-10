package com.pdg.adventure.server.tangible;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.support.DescriptionProvider;

/** Whatever way an item is described, being worn and giving light are added the same way. */
class ItemDescriptionTest {

    private Item lamp;

    @BeforeEach
    void setUp() {
        lamp = new Item(new DescriptionProvider("brass", "lamp"), true);
    }

    @Test
    void anOrdinaryItem_isDescribedAsItsThing() {
        assertThat(lamp.getShortDescription()).isEqualTo(new Thing(new DescriptionProvider("brass", "lamp")).getShortDescription());
        assertThat(lamp.getLongDescription()).doesNotContain("worn").doesNotContain("lit");
        assertThat(lamp.getEnrichedShortDescription()).doesNotContain("worn").doesNotContain("lit");
    }

    @Test
    void aWornItem_saysSo_inEveryDescription() {
        lamp.setIsWorn(true);

        assertThat(lamp.getShortDescription()).endsWith(" (worn)");
        assertThat(lamp.getLongDescription()).endsWith(" (worn)");
        assertThat(lamp.getEnrichedShortDescription()).endsWith(" (worn)");
    }

    @Test
    void aLitItem_saysItsLightLevel_inEveryDescription() {
        lamp.setLight(40);
        String lightLine = "\nThe brass lamp's light level is now 40.";

        assertThat(lamp.getShortDescription()).endsWith(" (lit)" + lightLine);
        assertThat(lamp.getLongDescription()).endsWith(" (lit)" + lightLine);
        assertThat(lamp.getEnrichedShortDescription()).endsWith(" (lit)" + lightLine);
    }

    @Test
    void aWornLitItem_saysWornFirst_thenLit() {
        lamp.setIsWorn(true);
        lamp.setLight(40);

        assertThat(lamp.getShortDescription()).contains(" (worn)  (lit)\nThe brass lamp's");
        assertThat(lamp.getLongDescription()).contains(" (worn)  (lit)\nThe brass lamp's");
        assertThat(lamp.getEnrichedShortDescription()).contains(" (worn)  (lit)\nThe brass lamp's");
    }
}
