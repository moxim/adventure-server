package com.pdg.adventure.server.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.AutoTakeActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.Adventure;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.server.mapping.ActionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappingRegistry;
import com.pdg.adventure.server.mapping.ConditionMappings;
import com.pdg.adventure.server.mapping.ItemActionMappings;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.support.TestMappings;
import com.pdg.adventure.support.TestRuns;

/** Items that are not placed are part of a run, but are in no container until a Create action puts them somewhere. */
@ExtendWith(SpringExtension.class)
@Import({ActionMappingRegistry.class, ConditionMappingRegistry.class, ItemActionMappings.class,
         ConditionMappings.class, AdventureMapper.class, VocabularyMapper.class, LocationMapper.class, ItemContainerMapper.class,
         ItemMapper.class, DirectionMapper.class, CommandMapper.class, CommandDescriptionMapper.class,
         CommandChainMapper.class, CommandProviderMapper.class, DescriptionMapper.class,
         VariableMapper.class})
class UnplacedItemsMappingTest {

    @Autowired
    private AdventureMapper adventureMapper;

    private final World world = new World();
    private final GameContext gameContext = new GameContext();
    private final RunContext run = TestRuns.with(world, gameContext);

    private VocabularyData vocabulary;
    private LocationData hall;
    private AdventureData adventure;
    private ItemData ghost;

    @BeforeEach
    void createAdventure() {
        vocabulary = new VocabularyData();
        hall = TestSupporter.createLocation("hall");
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
        adventure.setCurrentLocationId("hall");
        ghost = TestSupporter.createItem("ghost", "ghost", vocabulary);
        ghost.setContainable(true);
        TestSupporter.addUnplaced(adventure, ghost);
    }

    @Test
    void anUnplacedItem_isInTheWorldWithoutAContainer() {
        startRun();

        assertThat(world.item("ghost")).isNotNull();
        assertThat(world.item("ghost").getParentContainer()).isNull();
        assertThat(world.container(adventure.getUnplacedItems().getId())).isNull();
    }

    @Test
    void whatAnUnplacedHolderHolds_isInIt() {
        ItemContainerData chest = new ItemContainerData("chest");
        TestSupporter.createItem("chest", "chest", vocabulary).copyAttributesTo(chest);
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.setParentContainerId("chest");
        chest.getItems().add(coin);
        TestSupporter.addUnplaced(adventure, chest);

        startRun();

        assertThat(world.item("chest").getParentContainer()).isNull();
        assertThat(world.container("chest")).isSameAs(world.item("chest"));
        assertThat(world.item("coin").getParentContainer()).isSameAs(world.container("chest"));
    }

    @Test
    void aLocationsCommand_canNameAnUnplacedItem() {
        CommandData ringBell = TestSupporter.createCommand("ring", vocabulary);
        ringBell.addAction(createGhostInTheHall());
        hall.setCommandProviderData(TestSupporter.createCommandProvider("chain", ringBell));

        startRun();

        assertThat(world.location("hall").getCommandProvider().getAvailableCommands()).hasSize(1);
    }

    @Test
    void anUnplacedItemsOwnCommands_areMapped() {
        ghost.setCommandProviderData(TestSupporter.createCommandProvider(
                "chain", TestSupporter.createCommand("exorcise", vocabulary)));

        startRun();

        assertThat(world.item("ghost").getCommandProvider().getAvailableCommands()).hasSize(1);
    }

    @Test
    void anItemThatIsNotPlaced_isNeitherHereNorCarried() {
        startRun();
        HereConditionData here = new HereConditionData();
        here.setThingId("ghost");
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId("ghost");
        WornConditionData worn = new WornConditionData();
        worn.setThingId("ghost");

        assertThat(check(here)).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(check(carried)).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(check(worn)).isEqualTo(ExecutionResult.State.FAILURE);

        gameContext.setCurrentVerb("take");
        gameContext.setCurrentNoun("ghost");
        ExecutionResult taken = TestMappings.action(new AutoTakeActionData(), run).execute();
        assertThat(taken.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(taken.getResultMessage()).isEqualTo(SystemMessageKey.SM26.defaultText());
        assertThat(world.item("ghost").getParentContainer()).isNull();
    }

    @Test
    void createAction_bringsTheItemIntoPlay() {
        startRun();

        ExecutionResult created = TestMappings.action(createGhostInTheHall(), run).execute();

        assertThat(created.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(world.location("hall").contains(world.item("ghost"))).isTrue();
    }

    @Test
    void anItemThatIsNotPlaced_isNotWorn_evenIfItShallStartWorn() {
        ghost.setWorn(true);

        startRun();

        assertThat(check(wornGhost())).isEqualTo(ExecutionResult.State.FAILURE);
    }

    @Test
    void anItemThatStartsWorn_isNoLongerWorn_whenCreatedInALocation() {
        ghost.setWorn(true);
        startRun();

        ExecutionResult created = TestMappings.action(createGhostInTheHall(), run).execute();

        assertThat(created.getResultMessage()).contains("appears").doesNotContain("(worn)");
        assertThat(world.item("ghost").isWorn()).isFalse();
    }

    @Test
    void anItemThatStartsWorn_isWorn_whenCreatedInThePocket() {
        ghost.setWorn(true);
        startRun();
        CreateActionData create = createGhostInTheHall();
        create.setContainerId(adventure.getPlayerPocket().getId());

        TestMappings.action(create, run).execute();

        assertThat(check(wornGhost())).isEqualTo(ExecutionResult.State.SUCCESS);
    }

    private static WornConditionData wornGhost() {
        WornConditionData worn = new WornConditionData();
        worn.setThingId("ghost");
        return worn;
    }

    private CreateActionData createGhostInTheHall() {
        CreateActionData create = new CreateActionData();
        create.setThingId("ghost");
        create.setContainerId(hall.getItemContainerData().getId());
        return create;
    }

    private ExecutionResult.State check(PreConditionData aCondition) {
        return TestMappings.condition(aCondition, run).check().getExecutionState();
    }

    private void startRun() {
        Adventure mapped = adventureMapper.mapToBO(adventure, run);
        gameContext.setPocket(mapped.getPocket());
        gameContext.setCurrentLocation(world.location("hall"));
    }
}
