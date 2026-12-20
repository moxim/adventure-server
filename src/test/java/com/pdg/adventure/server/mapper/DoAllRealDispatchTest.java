package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Command;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.action.DoAllAction;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.FlowActionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.mapping.MediaActionMappings;
import com.pdg.adventure.server.mapping.VariableActionMappings;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestRuns;

/** A stored Do All action survives the real mapping and repeats the typed command. */
class DoAllRealDispatchTest {

    private final World world = new World();
    private AnnotationConfigApplicationContext context;
    private GameContext game;
    private GenericContainer pocket;
    private Location hall;
    private GenericContainer chest;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(GameContext.class,
                         CommandDescriptionMapper.class, CommandMapper.class, ActionMappingRegistry.class,
                         ConditionMappingRegistry.class, ItemActionMappings.class, VariableActionMappings.class,
                         MediaActionMappings.class, FlowActionMappings.class, ConditionMappings.class,
                         GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> mock(SavedGameService.class));
        context.refresh();
        game = context.getBean(GameContext.class);
        pocket = container("pocket", false);
        GenericContainer hallItems = container("hall items", false);
        hall = new Location(new DescriptionProvider("hall"), hallItems);
        hall.setId("hall");
        world.add(hall);
        chest = container("chest", true);
        hallItems.add(chest);
        game.setPocket(pocket);
        game.setCurrentLocation(hall);
        game.setUpWorkflows();
    }

    @AfterEach
    void closeContext() {
        context.close();
    }

    @Test
    void aStoredAction_repeatsTheTypedCommand() {
        Item lamp = new Item(new DescriptionProvider("lamp"), true);
        hall.getItemContainer().remove(chest);
        hall.getItemContainer().add(lamp);
        GenericCommandDescription takeAny = new GenericCommandDescription("take", VocabularyData.WILDCARD_NOUN);
        game.getWorkflow().addResponse(takeAny, new GenericCommand(takeAny, new AutoTakeAction(game, world.items())));
        game.setCurrentVerb("take");
        game.setCurrentNoun("all");

        mapped(DoAllScope.HERE, null).execute();

        assertThat(pocket.getContents()).containsExactly(lamp);
    }

    @ParameterizedTest
    @ValueSource(strings = {"hall", "pocket", "chest"})
    void thePlace_mayBeALocationThePocketOrAnItem(String anId) {
        Container expected = "hall".equals(anId) ? hall.getItemContainer() : world.container(anId);

        assertThat(mapped(DoAllScope.INSIDE, anId).getPlace()).isSameAs(expected);
    }

    @Test
    void anUnknownPlace_isReportedWhenTheGameIsLoaded() {
        assertThatThrownBy(() -> mapped(DoAllScope.INSIDE, "missing")).isInstanceOf(IllegalStateException.class)
                                                                     .hasMessageContaining("missing");
        assertThat(mapped(DoAllScope.WORN, "missing").getPlace()).isNull();
    }

    private DoAllAction mapped(DoAllScope aScope, String aContainerId) {
        DoAllActionData data = new DoAllActionData();
        data.setScope(aScope);
        data.setContainerId(aContainerId);
        CommandData commandData = new CommandData(new CommandDescriptionData("take||all"));
        commandData.addAction(data);

        Command command = context.getBean(CommandMapper.class).mapToBO(commandData, TestRuns.with(world, game));

        return (DoAllAction) command.getActions().getFirst();
    }

    private GenericContainer container(String anId, boolean isItem) {
        DescriptionProvider description = new DescriptionProvider(anId);
        GenericContainer result = isItem ? new GenericContainer(description, 10, true)
                                         : new GenericContainer(description, 10);
        result.setId(anId);
        world.add((Container) result);
        return result;
    }
}
