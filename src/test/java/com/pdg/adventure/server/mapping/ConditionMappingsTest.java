package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.model.condition.TimeoutConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.condition.Adjective2Condition;
import com.pdg.adventure.server.condition.AdverbCondition;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.ChanceCondition;
import com.pdg.adventure.server.condition.ClickedCondition;
import com.pdg.adventure.server.condition.EqualsCondition;
import com.pdg.adventure.server.condition.GreaterThanCondition;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.condition.ItemAtCondition;
import com.pdg.adventure.server.condition.LessThanCondition;
import com.pdg.adventure.server.condition.Noun2Condition;
import com.pdg.adventure.server.condition.PlayerAtCondition;
import com.pdg.adventure.server.condition.PrepositionCondition;
import com.pdg.adventure.server.condition.SameCondition;
import com.pdg.adventure.server.condition.WornCondition;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestRuns;

/** The mappings of {@link ConditionMappings}; carries over the assertions of the former per-type mapper tests. */
class ConditionMappingsTest {

    private final ConditionMappingRegistry registry = new ConditionMappingRegistry(List.of(new ConditionMappings()));
    private final World world = new World();
    private final RunContext run = TestRuns.with(world);
    private Item crown;
    private Location cave;

    @BeforeEach
    void setUp() {
        crown = new Item(new DescriptionProvider("golden", "crown"), true);
        crown.setId("golden-crown");
        world.add(crown);
        cave = new Location(new DescriptionProvider("dark", "cave"),
                            new GenericContainer(new DescriptionProvider("pocket"), 5));
        cave.setId("dark-cave");
        world.add(cave);
    }

    private PreCondition map(PreConditionData aData, String anId) {
        aData.setId(anId);
        return registry.toCondition(aData, run);
    }

    @Test
    void adjective2_carriesTheTextAndId() {
        Adjective2ConditionData data = new Adjective2ConditionData();
        data.setAdjective2Text("ancient");

        Adjective2Condition result = (Adjective2Condition) map(data, "adj2-1");

        assertThat(result.getId()).isEqualTo("adj2-1");
        assertThat(result.getAdjective2()).isEqualTo("ancient");
    }

    @Test
    void adverb_carriesTheTextAndId() {
        AdverbConditionData data = new AdverbConditionData();
        data.setAdverbText("slowly");

        AdverbCondition result = (AdverbCondition) map(data, "adv-1");

        assertThat(result.getId()).isEqualTo("adv-1");
        assertThat(result.getAdverb()).isEqualTo("slowly");
    }

    @Test
    void noun2_carriesTheTextAndId() {
        Noun2ConditionData data = new Noun2ConditionData();
        data.setNoun2Text("machine");

        Noun2Condition result = (Noun2Condition) map(data, "noun2-1");

        assertThat(result.getId()).isEqualTo("noun2-1");
        assertThat(result.getNoun2()).isEqualTo("machine");
    }

    @Test
    void preposition_carriesTheTextAndId() {
        PrepositionConditionData data = new PrepositionConditionData();
        data.setPrepositionText("on");

        PrepositionCondition result = (PrepositionCondition) map(data, "prep-1");

        assertThat(result.getId()).isEqualTo("prep-1");
        assertThat(result.getPreposition()).isEqualTo("on");
    }

    @Test
    void carried_resolvesTheItem() {
        CarriedConditionData data = new CarriedConditionData();
        data.setThingId("golden-crown");

        CarriedCondition result = (CarriedCondition) map(data, "carried-condition-001");

        assertThat(result.getId()).isEqualTo("carried-condition-001");
        assertThat(result.getItem()).isSameAs(crown);
    }

    @Test
    void here_resolvesTheThing() {
        HereConditionData data = new HereConditionData();
        data.setThingId("golden-crown");

        HereCondition result = (HereCondition) map(data, "here-condition-001");

        assertThat(result.getId()).isEqualTo("here-condition-001");
        assertThat(result.getThing()).isSameAs(crown);
    }

    @Test
    void worn_resolvesTheThing() {
        WornConditionData data = new WornConditionData();
        data.setThingId("golden-crown");

        WornCondition result = (WornCondition) map(data, "worn-001");

        assertThat(result.getId()).isEqualTo("worn-001");
        assertThat(result.getThing()).isSameAs(crown);
    }

    @Test
    void itemAt_resolvesBothItemAndLocation() {
        ItemAtConditionData data = new ItemAtConditionData();
        data.setThingId("golden-crown");
        data.setLocationId("dark-cave");

        ItemAtCondition result = (ItemAtCondition) map(data, "itemAt-001");

        assertThat(result.getId()).isEqualTo("itemAt-001");
        assertThat(result.getThing()).isSameAs(crown);
        assertThat(result.getLocation()).isSameAs(cave);
    }

    @Test
    void playerAt_resolvesTheLocation() {
        PlayerAtConditionData data = new PlayerAtConditionData();
        data.setLocationId("dark-cave");

        PlayerAtCondition result = (PlayerAtCondition) map(data, "playerAt-001");

        assertThat(result.getId()).isEqualTo("playerAt-001");
        assertThat(result.getLocation()).isSameAs(cave);
    }

    @Test
    void chance_carriesTheValue() {
        ChanceConditionData data = new ChanceConditionData();
        data.setValue(75);

        ChanceCondition result = (ChanceCondition) map(data, "chance-001");

        assertThat(result.getId()).isEqualTo("chance-001");
        assertThat(result.getChance()).isEqualTo(75);
    }

    @Test
    void clicked_carriesTheCell() {
        ClickedConditionData data = new ClickedConditionData();
        data.setX0(3);
        data.setY0(4);
        data.setX1(6);
        data.setY1(8);

        ClickedCondition result = (ClickedCondition) map(data, "clicked-001");

        assertThat(result.getId()).isEqualTo("clicked-001");
        assertThat(result.getX0()).isEqualTo(3);
        assertThat(result.getY0()).isEqualTo(4);
        assertThat(result.getX1()).isEqualTo(6);
        assertThat(result.getY1()).isEqualTo(8);
    }

    @Test
    void clicked_withoutASecondCorner_isTheSingleCell() {
        ClickedConditionData data = new ClickedConditionData();
        data.setX0(3);
        data.setY0(4);

        ClickedCondition result = (ClickedCondition) map(data, "clicked-002");

        assertThat(result.getX1()).isEqualTo(3);
        assertThat(result.getY1()).isEqualTo(4);
    }

    @Test
    void equals_usesTheRunsVariables() {
        EqualsConditionData data = new EqualsConditionData();
        data.setVariableName("score");
        data.setValue(100);

        EqualsCondition result = (EqualsCondition) map(data, "equals-001");

        assertThat(result.getId()).isEqualTo("equals-001");
        assertThat(result.getVariableName()).isEqualTo("score");
        assertThat(result.getValue()).isEqualTo(100);
        assertThat(result.getVariableProvider()).isSameAs(run.variables());
    }

    @Test
    void greaterThan_usesTheRunsVariables() {
        GreaterThanConditionData data = new GreaterThanConditionData();
        data.setVariableName("score");
        data.setValue(50);

        GreaterThanCondition result = (GreaterThanCondition) map(data, "gt-001");

        assertThat(result.getId()).isEqualTo("gt-001");
        assertThat(result.getVariableName()).isEqualTo("score");
        assertThat(result.getValue()).isEqualTo(50);
        assertThat(result.getVariableProvider()).isSameAs(run.variables());
    }

    @Test
    void lessThan_usesTheRunsVariables() {
        LessThanConditionData data = new LessThanConditionData();
        data.setVariableName("health");
        data.setValue(10);

        LessThanCondition result = (LessThanCondition) map(data, "lt-001");

        assertThat(result.getId()).isEqualTo("lt-001");
        assertThat(result.getVariableName()).isEqualTo("health");
        assertThat(result.getValue()).isEqualTo(10);
        assertThat(result.getVariableProvider()).isSameAs(run.variables());
    }

    @Test
    void same_usesTheRunsVariables() {
        SameConditionData data = new SameConditionData();
        data.setFirstVariableName("colour");
        data.setSecondVariableName("targetColour");

        SameCondition result = (SameCondition) map(data, "same-001");

        assertThat(result.getId()).isEqualTo("same-001");
        assertThat(result.getVariableNameOne()).isEqualTo("colour");
        assertThat(result.getVariableNameTwo()).isEqualTo("targetColour");
        assertThat(result.getVariableProvider()).isSameAs(run.variables());
    }

    @Test
    void timeout_keepsTheId() {
        assertThat(map(new TimeoutConditionData(), "timeout-1").getId()).isEqualTo("timeout-1");
    }
}
