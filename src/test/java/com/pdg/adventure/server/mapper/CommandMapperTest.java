package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.api.Command;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.server.action.QuitAction;
import com.pdg.adventure.server.action.TakeAction;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.ChanceCondition;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.FlowActionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.mapping.MediaActionMappings;
import com.pdg.adventure.server.mapping.VariableActionMappings;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestRuns;

/** CommandMapper maps the description, the actions in order and the conditions, through the mapping registries. */
class CommandMapperTest {

    private final CommandMapper mapper = commandMapper();
    private final World world = new World();
    private final RunContext run = TestRuns.with(world);
    private Item lamp;

    static CommandMapper commandMapper() {
        return new CommandMapper(new CommandDescriptionMapper(),
                                 new ActionMappingRegistry(List.of(
                                         new ItemActionMappings(), new VariableActionMappings(),
                                         new MediaActionMappings(),
                                         new FlowActionMappings(mock(GameStateSnapshotter.class),
                                                                mock(SavedGameService.class)))),
                                 new ConditionMappingRegistry(List.of(new ConditionMappings())));
    }

    @BeforeEach
    void setUp() {
        lamp = new Item(new DescriptionProvider("lamp"), true);
        lamp.setId("lamp");
        world.add(lamp);
    }

    private static CommandData command() {
        CommandData data = new CommandData(new CommandDescriptionData("take||lamp"));
        data.setId("cmd-1");
        return data;
    }

    @Test
    void mapsActionsAndConditionsThroughTheRegistries() {
        CommandData data = command();
        TakeActionData take = new TakeActionData();
        take.setId("take-1");
        take.setThingId("lamp");
        data.addAction(take);
        CarriedConditionData carried = new CarriedConditionData();
        carried.setId("carried-1");
        carried.setThingId("lamp");
        data.getPreConditions().add(carried);

        Command result = mapper.mapToBO(data, run);

        assertThat(result.getId()).isEqualTo("cmd-1");
        assertThat(result.getDescription().getVerb()).isEqualTo("take");
        assertThat(result.getDescription().getNoun()).isEqualTo("lamp");
        assertThat(result.getActions()).singleElement().isInstanceOf(TakeAction.class);
        assertThat(((TakeAction) result.getActions().getFirst()).getId()).isEqualTo("take-1");
        assertThat(result.getPreconditions()).singleElement().isInstanceOf(CarriedCondition.class);
        assertThat(result.getPreconditions().getFirst().getId()).isEqualTo("carried-1");
        assertThat(((CarriedCondition) result.getPreconditions().getFirst()).getItem()).isSameAs(lamp);
    }

    @Test
    void handlesACommandWithNoActions() {
        Command result = mapper.mapToBO(command(), run);

        assertThat(result.getActions()).isEmpty();
        assertThat(result.getPreconditions()).isEmpty();
    }

    @Test
    void mapsActionsInOrder() {
        CommandData data = command();
        TakeActionData take = new TakeActionData();
        take.setThingId("lamp");
        data.addAction(take);
        data.addAction(new QuitActionData());

        Command result = mapper.mapToBO(data, run);

        assertThat(result.getActions()).hasSize(2);
        assertThat(result.getActions().get(0)).isInstanceOf(TakeAction.class);
        assertThat(result.getActions().get(1)).isInstanceOf(QuitAction.class);
    }

    @Test
    void mapsConditionsInOrder() {
        CommandData data = command();
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId("lamp");
        ChanceConditionData chance = new ChanceConditionData();
        chance.setValue(50);
        data.getPreConditions().add(carried);
        data.getPreConditions().add(chance);

        Command result = mapper.mapToBO(data, run);

        assertThat(result.getPreconditions()).hasSize(2);
        assertThat(result.getPreconditions().get(0)).isInstanceOf(CarriedCondition.class);
        assertThat(result.getPreconditions().get(1)).isInstanceOf(ChanceCondition.class);
    }
}
