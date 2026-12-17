package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import com.pdg.adventure.model.SavedGameData;
import com.pdg.adventure.server.location.Location;


import com.pdg.adventure.api.Command;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.LoadGameActionData;
import com.pdg.adventure.model.action.SaveGameActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.action.LoadGameAction;
import com.pdg.adventure.server.action.SaveGameAction;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.GameStateSnapshotter;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.service.SavedGameService;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.FlowActionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.mapping.MediaActionMappings;
import com.pdg.adventure.server.mapping.VariableActionMappings;

/** Proves SaveGame/LoadGame survive real CommandMapper dispatch, i.e. their mappers are auto-registered. */
class SaveLoadRealDispatchTest {

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void saveAndLoadGameData_dispatchThroughTheRealMapperRegistry() {
        context = new AnnotationConfigApplicationContext();
        context.register(GameContext.class,
                         CommandDescriptionMapper.class, CommandMapper.class, ActionMappingRegistry.class,
                         ConditionMappingRegistry.class, ItemActionMappings.class, VariableActionMappings.class,
                         MediaActionMappings.class, FlowActionMappings.class, ConditionMappings.class,
                         GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> new SavedGameService(mock(SavedGameRepository.class)));
        context.refresh();
        CommandMapper commandMapper = context.getBean(CommandMapper.class);

        CommandData save = new CommandData(new CommandDescriptionData("save||~"));
        save.addAction(new SaveGameActionData());
        CommandData load = new CommandData(new CommandDescriptionData("load||~"));
        load.addAction(new LoadGameActionData());

        Command mappedSave = commandMapper.mapToBO(save, run());
        Command mappedLoad = commandMapper.mapToBO(load, run());

        assertThat(mappedSave.getActions()).singleElement().isInstanceOf(SaveGameAction.class);
        assertThat(mappedLoad.getActions()).singleElement().isInstanceOf(LoadGameAction.class);
    }

    @Test
    void loadRestoresIntoTheCurrentRun() {
        Map<String, SavedGameData> store = new HashMap<>();
        context = new AnnotationConfigApplicationContext();
        context.register(GameContext.class, ActionMappingRegistry.class, ConditionMappingRegistry.class,
                         ItemActionMappings.class, VariableActionMappings.class, MediaActionMappings.class,
                         FlowActionMappings.class, ConditionMappings.class, GameStateSnapshotter.class);
        context.registerBean(SavedGameService.class, () -> new SavedGameService(repositoryOver(store)));
        context.refresh();
        ActionMappingRegistry actions = context.getBean(ActionMappingRegistry.class);
        RunContext runA = runOfTheDemo();
        RunContext runB = runOfTheDemo();
        runA.variables().set("score", 5);
        runA.game().setCurrentNoun("1");
        actions.toAction(new SaveGameActionData(), runA).execute();
        runA.variables().set("score", 9);

        // run B took over; the player loads slot 1 there
        runB.game().setCurrentNoun("1");
        actions.toAction(new LoadGameActionData(), runB).execute();

        assertThat(runB.variables().getAllAsMap()).containsEntry("score", 5);
        assertThat(runB.game().getCurrentLocation()).isSameAs(runB.world().location("hall"));
        assertThat(runA.variables().getAllAsMap()).containsEntry("score", 9);
    }

    private static RunContext runOfTheDemo() {
        Location hall = mock(Location.class);
        when(hall.getId()).thenReturn("hall");
        when(hall.getLookDescription()).thenReturn(new Location.LocationDescription("A hall.", null));
        World world = new World();
        world.add(hall);
        GameContext game = new GameContext();
        game.setCurrentLocation(hall);
        game.setRunIdentity(new GameContext.RunIdentity("player-1", "adv-1", "Demo", "1.0"));
        return TestRuns.with(world, game);
    }

    private static SavedGameRepository repositoryOver(Map<String, SavedGameData> aStore) {
        SavedGameRepository repository = mock(SavedGameRepository.class);
        when(repository.save(any(SavedGameData.class))).thenAnswer(invocation -> {
            SavedGameData data = invocation.getArgument(0);
            aStore.put(data.getId(), data);
            return data;
        });
        when(repository.findById(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(aStore.get(invocation.<String>getArgument(0))));
        return repository;
    }

    private final World world = new World();

    private RunContext run() {
        return TestRuns.with(world, context.getBean(GameContext.class));
    }
}
