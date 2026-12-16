package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.model.TypeAliasTest;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.ChanceCondition;
import com.pdg.adventure.server.condition.NotCondition;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestRuns;

class ConditionMappingRegistryTest {

    static ConditionMappingRegistry allMappings() {
        return new ConditionMappingRegistry(List.of(new ConditionMappings()));
    }

    @Test
    void everyConditionTypeHasAMapping() {
        ConditionMappingRegistry registry = allMappings();

        for (Class<?> type : TypeAliasTest.concreteSubclassesOf(PreConditionData.class,
                                                                "com.pdg.adventure.model.condition")) {
            assertThat(registry.isMapped(type)).as(type.getSimpleName()).isTrue();
        }
    }

    @Test
    void setsTheIdFromTheData() {
        ChanceConditionData data = new ChanceConditionData();
        data.setId("c1");
        data.setValue(50);

        var condition = allMappings().toCondition(data, TestRuns.empty());

        assertThat(condition).isInstanceOf(ChanceCondition.class);
        assertThat(condition.getId()).isEqualTo("c1");
    }

    @Test
    void anUnknownTypeIsRefused() {
        PreConditionData unknown = new PreConditionData() {};

        assertThatThrownBy(() -> allMappings().toCondition(unknown, TestRuns.empty()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("No mapping for condition type: ");
    }

    @Test
    void aDuplicateTypeIsRefused() {
        ConditionMappingCatalogue chanceOnly = () -> List.of(
                ConditionMapping.map(ChanceConditionData.class, (d, run) -> new ChanceCondition(d.getValue())));

        assertThatThrownBy(() -> new ConditionMappingRegistry(List.of(chanceOnly, chanceOnly)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ChanceConditionData");
    }

    @Test
    void aCatalogueCannotMapNotItself() {
        ConditionMappingCatalogue notAgain = () -> List.of(
                ConditionMapping.map(NotConditionData.class, (d, run) -> new ChanceCondition(50)));

        assertThatThrownBy(() -> new ConditionMappingRegistry(List.of(notAgain)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NotConditionData");
    }

    @Test
    void notWrapsTheMappedInnerCondition() {
        World world = new World();
        Item lamp = new Item(new DescriptionProvider("lamp"), true);
        lamp.setId("lamp");
        world.add(lamp);
        RunContext run = TestRuns.with(world);
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId("lamp");
        NotConditionData not = new NotConditionData();
        not.setId("not-1");
        not.setPreCondition(carried);

        var result = allMappings().toCondition(not, run);

        assertThat(result).isInstanceOf(NotCondition.class);
        assertThat(result.getId()).isEqualTo("not-1");
        assertThat(((NotCondition) result).getWrappedCondition()).isInstanceOf(CarriedCondition.class);
        assertThat(((CarriedCondition) ((NotCondition) result).getWrappedCondition()).getItem()).isSameAs(lamp);
    }

    @Test
    void deeplyNestedNotConditionsAreMapped() {
        ChanceConditionData chance = new ChanceConditionData();
        chance.setValue(10);
        NotConditionData inner = new NotConditionData();
        inner.setPreCondition(chance);
        NotConditionData outer = new NotConditionData();
        outer.setId("double-not-condition");
        outer.setPreCondition(inner);

        var result = (NotCondition) allMappings().toCondition(outer, TestRuns.empty());

        assertThat(result.getId()).isEqualTo("double-not-condition");
        assertThat(result.getWrappedCondition()).isInstanceOf(NotCondition.class);
    }
}
