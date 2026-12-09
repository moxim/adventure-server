package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

/** What "the item the player named" means: the typed noun, narrowed by the typed adjective when one item has it. */
class NamedItemsTest {

    private GameContext gameContext;
    private NamedItems named;
    private GenericContainer box;
    private Item gold;
    private Item silver;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        named = new NamedItems(gameContext);
        box = new GenericContainer(new DescriptionProvider("box"), 10);
        gold = add("gold", "coin");
        silver = add("silver", "coin");
        add("iron", "key");
    }

    @Test
    void theNounPicksTheItems() {
        type("", "coin");

        assertThat(named.in(box)).containsExactly(gold, silver);
        assertThat(named.first(box)).contains(gold);
    }

    @Test
    void aTypedAdjectiveThatSomeItemHas_narrowsTheChoice() {
        type("silver", "coin");

        assertThat(named.in(box)).containsExactly(silver);
        assertThat(named.first(box)).contains(silver);
    }

    @Test
    void aTypedAdjectiveNoItemHas_isIgnored() {
        type("copper", "coin");

        assertThat(named.in(box)).containsExactly(gold, silver);
    }

    @Test
    void noMatchingItem_orNoContainer_givesNothing() {
        type("", "lamp");

        assertThat(named.in(box)).isEmpty();
        assertThat(named.first(box)).isEmpty();
        assertThat(named.in(null)).isEmpty();
        assertThat(named.first(null)).isEmpty();
    }

    @Test
    void noNoun_isReportedAsSuch() {
        type("", "");

        assertThat(named.hasNoun()).isFalse();
        type("", "coin");
        assertThat(named.hasNoun()).isTrue();
        assertThat(named.noun()).isEqualTo("coin");
    }

    private void type(String anAdjective, String aNoun) {
        gameContext.setCurrentAdjective(anAdjective);
        gameContext.setCurrentNoun(aNoun);
    }

    private Item add(String anAdjective, String aNoun) {
        Item item = new Item(new DescriptionProvider(anAdjective, aNoun), true);
        box.add(item);
        return item;
    }
}
