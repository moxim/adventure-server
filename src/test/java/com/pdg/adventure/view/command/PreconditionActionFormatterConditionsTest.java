package com.pdg.adventure.view.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.model.condition.*;

class PreconditionActionFormatterConditionsTest {

    private final AdventureData adventureData = new AdventureData();
    private final PreconditionActionFormatter formatter = new PreconditionActionFormatter(adventureData);

    private static HereConditionData here(String id) {
        HereConditionData h = new HereConditionData();
        h.setThingId(id);
        return h;
    }

    @Test
    void here() {
        assertThat(formatter.formatCondition(here("bucket"))).isEqualTo("HERE bucket");
    }

    @Test
    void carried() {
        CarriedConditionData c = new CarriedConditionData();
        c.setThingId("key");
        assertThat(formatter.formatCondition(c)).isEqualTo("CARRIED key");
    }

    @Test
    void here_carried_worn_ofTheTypedItem_showTheWildcard() {
        HereConditionData h = new HereConditionData();
        h.setTypedItem(true);
        CarriedConditionData c = new CarriedConditionData();
        c.setTypedItem(true);
        WornConditionData w = new WornConditionData();
        w.setTypedItem(true);
        assertThat(formatter.formatCondition(h)).isEqualTo("HERE ~");
        assertThat(formatter.formatCondition(c)).isEqualTo("CARRIED ~");
        assertThat(formatter.formatCondition(w)).isEqualTo("WORN ~");
    }

    @Test
    void worn() {
        WornConditionData c = new WornConditionData();
        c.setThingId("cloak");
        assertThat(formatter.formatCondition(c)).isEqualTo("WORN cloak");
    }

    @Test
    void playerAt() {
        PlayerAtConditionData c = new PlayerAtConditionData();
        c.setLocationId("cave");
        assertThat(formatter.formatCondition(c)).isEqualTo("PLAYER AT cave");
    }

    @Test
    void itemAt() {
        ItemAtConditionData c = new ItemAtConditionData();
        c.setThingId("gem");
        c.setLocationId("vault");
        assertThat(formatter.formatCondition(c)).isEqualTo("ITEM gem AT vault");
    }

    @Test
    void equals_() {
        EqualsConditionData c = new EqualsConditionData();
        c.setVariableName("score");
        c.setValue(5);
        assertThat(formatter.formatCondition(c)).isEqualTo("VAR score =? 5");
    }

    @Test
    void greaterThan() {
        GreaterThanConditionData c = new GreaterThanConditionData();
        c.setVariableName("score");
        c.setValue(3);
        assertThat(formatter.formatCondition(c)).isEqualTo("VAR score >? 3");
    }

    @Test
    void lowerThan() {
        LessThanConditionData c = new LessThanConditionData();
        c.setVariableName("score");
        c.setValue(10);
        assertThat(formatter.formatCondition(c)).isEqualTo("VAR score <? 10");
    }

    @Test
    void same() {
        SameConditionData c = new SameConditionData();
        c.setFirstVariableName("a");
        c.setSecondVariableName("b");
        assertThat(formatter.formatCondition(c)).isEqualTo("VAR a =? b");
    }

    @Test
    void chance() {
        ChanceConditionData c = new ChanceConditionData();
        c.setValue(75);
        assertThat(formatter.formatCondition(c)).isEqualTo("CHANCE <? 75");
    }

    @Test
    void preposition() {
        PrepositionConditionData c = new PrepositionConditionData();
        c.setPrepositionText("on");
        assertThat(formatter.formatCondition(c)).isEqualTo("PREPOSITION =? on");
    }

    @Test
    void adverb() {
        AdverbConditionData c = new AdverbConditionData();
        c.setAdverbText("slowly");
        assertThat(formatter.formatCondition(c)).isEqualTo("ADVERB =? slowly");
    }

    @Test
    void noun2() {
        Noun2ConditionData c = new Noun2ConditionData();
        c.setNoun2Text("machine");
        assertThat(formatter.formatCondition(c)).isEqualTo("NOUN2 =? machine");
    }

    @Test
    void adjective2() {
        Adjective2ConditionData c = new Adjective2ConditionData();
        c.setAdjective2Text("ancient");
        assertThat(formatter.formatCondition(c)).isEqualTo("ADJECTIVE2 =? ancient");
    }

    @Test
    void notWrapsLeafWithPrefix() {
        NotConditionData not = new NotConditionData();
        not.setPreCondition(here("dragon"));
        assertThat(formatter.formatCondition(not)).isEqualTo("NOT_HERE dragon");
    }

    @Test
    void nullConditionIsRenderedSafely() {
        assertThat(formatter.formatCondition(null)).isEqualTo("?");
    }

    @Test
    void blankThingIdIsRenderedSafely() {
        assertThat(formatter.formatCondition(here(null))).isEqualTo("HERE ?");
    }

    @Test
    void formatConditionsReturnsOneLinePerEntry() {
        NotConditionData n1 = new NotConditionData();
        n1.setPreCondition(here("dragon"));
        NotConditionData n2 = new NotConditionData();
        n2.setPreCondition(here("chest"));
        assertThat(formatter.formatConditions(List.of(n1, n2)))
                .containsExactly("NOT_HERE dragon", "NOT_HERE chest");
    }

    @Test
    void formatConditionsHandlesNullList() {
        assertThat(formatter.formatConditions(null)).isEmpty();
    }

    @Test
    void resolvesThingIdToItemDescription() {
        ItemData bucket = new ItemData();
        bucket.setId("item-1");
        bucket.setDescriptionData(new DescriptionData("bucket", "a metal bucket"));
        adventureData.getPlayerPocket().getItems().add(bucket);
        // Formatter indexes items at construction time, so build a fresh one after adding the item.
        PreconditionActionFormatter f = new PreconditionActionFormatter(adventureData);
        assertThat(f.formatCondition(here("item-1"))).isEqualTo("HERE bucket");
    }

    @Test
    void clicked() {
        ClickedConditionData c = new ClickedConditionData();
        c.setX0(3);
        c.setY0(4);
        c.setX1(6);
        c.setY1(8);
        assertThat(formatter.formatCondition(c)).isEqualTo("CLICKED 3, 4, 6, 8");
    }

    @Test
    void clicked_negated() {
        ClickedConditionData c = new ClickedConditionData();
        c.setX0(3);
        c.setY0(4);
        c.setX1(6);
        c.setY1(8);
        NotConditionData not = new NotConditionData();
        not.setPreCondition(c);
        assertThat(formatter.formatCondition(not)).isEqualTo("NOT_CLICKED 3, 4, 6, 8");
    }

    @Test
    void timeout() {
        assertThat(formatter.formatCondition(new TimeoutConditionData())).isEqualTo("TIMEOUT");
    }

    @Test
    void timeout_negated() {
        NotConditionData not = new NotConditionData();
        not.setPreCondition(new TimeoutConditionData());
        assertThat(formatter.formatCondition(not)).isEqualTo("NOT_TIMEOUT");
    }

    @Test
    void clicked_storedAsASingleCell_showsItAsBothCorners() {
        ClickedConditionData c = new ClickedConditionData();
        c.setX0(3);
        c.setY0(4);
        assertThat(formatter.formatCondition(c)).isEqualTo("CLICKED 3, 4, 3, 4");
    }

    @Test
    void clicked_withoutCoordinates_showsPlaceholders() {
        assertThat(formatter.formatCondition(new ClickedConditionData())).isEqualTo("CLICKED ?, ?, ?, ?");
    }
}
