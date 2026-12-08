package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** What a holder holds counts against the weight limit of whoever picks it up. */
class CarryLimitsHoldingTest {

    @Test
    void aLoadedCat_isTooHeavyForAPocketThatCouldCarryTheCatAlone() {
        GenericContainer pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        pocket.setMaxWeight(5);
        GenericContainer cat = new GenericContainer(new DescriptionProvider("cat"), 10, true);
        Item gold = new Item(new DescriptionProvider("gold"), true);
        gold.setWeight(5);
        cat.add(gold);

        assertThat(CarryLimits.refusalFor(pocket, cat))
                .contains(SystemMessageKey.SM43.defaultText().formatted("cat"));
    }
}
