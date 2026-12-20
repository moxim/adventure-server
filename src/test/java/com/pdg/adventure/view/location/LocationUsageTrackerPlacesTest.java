package com.pdg.adventure.view.location;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** Every place a command can live counts as a use of a location, except the location's own commands. */
class LocationUsageTrackerPlacesTest {

    private VocabularyData vocabulary;
    private ItemData lamp;
    private LocationData hall;
    private LocationData cellar;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        hall = TestSupporter.createLocation("hall", lamp);
        cellar = TestSupporter.createLocation("cellar");
        cellar.getItemContainerData().setId("cellar-container");
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall, cellar);
    }

    @Test
    void aResponseThatMovesThePlayer_isAUsage() {
        adventure.getWorkflowData().getInterceptorCommands().add(commandWith(movePlayerToCellar()));

        assertThat(blockingUsages()).singleElement().satisfies(usage -> {
            assertThat(usage.getUsageType()).isEqualTo("Move Action");
            assertThat(usage.getDisplayText()).contains("Response", "Action #1").doesNotContain("null");
        });
    }

    @Test
    void anItemsCommand_isAUsage() {
        lamp.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(movePlayerToCellar())));

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains("Item 'a lamp' in 'hall'"));
    }

    @Test
    void aPocketItemsCommand_isAUsage() {
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(movePlayerToCellar())));
        adventure.getPlayerPocket().getItems().add(coin);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains("Item 'a coin' (in pocket)")
                                                                      .doesNotContain("null"));
    }

    @Test
    void aDirectionsCommandThatMovesThePlayer_isAUsage() {
        DirectionData direction = new DirectionData();
        direction.setDestinationId("elsewhere");
        direction.setCommandData(commandWith(movePlayerToCellar()));
        hall.getDirectionsData().add(direction);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Move Action"));
    }

    @ParameterizedTest
    @CsvSource({"MOVE_ITEM, Move Item Action", "LIST_AT, List At Action", "CREATE_CONTAINER, Create Action",
                "CREATE_LOCATION, Create Action", "DO_ALL, Do All Action",
                "AUTO_TAKE_2, AutoTake2 Action"})
    void anActionNamingTheLocationsItemContainer_isAUsage(String aKind, String anExpectedType) {
        adventure.getWorkflowData().getCommands().add(commandWith(actionNamingCellar(aKind)));

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo(anExpectedType));
    }

    @Test
    void aPlayerAtCondition_isAUsage() {
        PlayerAtConditionData condition = new PlayerAtConditionData();
        condition.setLocationId("cellar");
        adventure.getWorkflowData().getCommands().add(commandWithCondition(condition));

        assertThat(blockingUsages()).singleElement().satisfies(usage -> {
            assertThat(usage.getUsageType()).isEqualTo("Player At Condition");
            assertThat(usage.getDisplayText()).contains("Workflow II entry", "Condition #1");
        });
    }

    @Test
    void anItemAtConditionInsideNot_isAUsage() {
        ItemAtConditionData inner = new ItemAtConditionData();
        inner.setThingId("lamp");
        inner.setLocationId("cellar");
        NotConditionData not = new NotConditionData();
        not.setPreCondition(inner);
        adventure.getWorkflowData().getCommands().add(commandWithCondition(not));

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Item At Condition"));
    }

    @Test
    void aDirectionLeadingToTheLocation_isAUsageEvenWithoutAName() {
        DirectionData direction = new DirectionData();
        direction.setDestinationId("cellar");
        hall.getDirectionsData().add(direction);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Direction"));
    }

    @Test
    void theLocationsOwnCommandsAndItems_doNotBlockItsDeletion() {
        ListAtActionData listOwnItems = new ListAtActionData();
        listOwnItems.setContainerId("cellar-container");
        cellar.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(listOwnItems)));
        ItemData rope = TestSupporter.createItem("rope", "rope", vocabulary);
        rope.setCommandProviderData(TestSupporter.createCommandProvider("chain2", commandWith(movePlayerToCellar())));
        cellar.getItemContainerData().getItems().add(rope);

        assertThat(blockingUsages()).isEmpty();
    }

    private List<LocationUsageTracker.LocationUsage> blockingUsages() {
        return LocationUsageTracker.findLocationUsages(adventure, "cellar");
    }

    private CommandData commandWith(ActionData anAction) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.addAction(anAction);
        return command;
    }

    private CommandData commandWithCondition(PreConditionData aCondition) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.getPreConditions().add(aCondition);
        return command;
    }

    private static MovePlayerActionData movePlayerToCellar() {
        MovePlayerActionData move = new MovePlayerActionData();
        move.setLocationId("cellar");
        return move;
    }

    private static ActionData actionNamingCellar(String aKind) {
        return switch (aKind) {
            case "MOVE_ITEM" -> new MoveItemActionData("lamp", "cellar-container");
            case "LIST_AT" -> {
                ListAtActionData listAt = new ListAtActionData();
                listAt.setContainerId("cellar-container");
                yield listAt;
            }
            case "CREATE_CONTAINER" -> create("cellar-container");
            case "AUTO_TAKE_2" -> {
                AutoTake2ActionData takeOut = new AutoTake2ActionData();
                takeOut.setContainerId("cellar");
                yield takeOut;
            }
            case "DO_ALL" -> {
                DoAllActionData doAll = new DoAllActionData();
                doAll.setScope(DoAllScope.INSIDE);
                doAll.setContainerId("cellar");
                yield doAll;
            }
            default -> create("cellar");
        };
    }

    private static CreateActionData create(String aContainerProviderId) {
        CreateActionData create = new CreateActionData();
        create.setThingId("lamp");
        create.setContainerId(aContainerProviderId);
        return create;
    }

    @Test
    void movingSomethingIntoAHolderThere_blocksDeletingTheLocation() {
        ItemContainerData cat = new ItemContainerData("cat");
        cat.setId("cat");
        cellar.getItemContainerData().getItems().add(cat);
        adventure.getWorkflowData().getCommands().add(TestSupporter.createCommand("command", vocabulary));
        adventure.getWorkflowData().getCommands().getFirst().addAction(new MoveItemActionData("lamp", "cat"));

        assertThat(LocationUsageTracker.findLocationUsages(adventure, "cellar")).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Move Item Action"));
    }

    @Test
    void anOrderNamingTheLocation_isAUsage() {
        CommandData command = TestSupporter.createCommand("go", vocabulary);
        command.addAction(new MoveItemActionData("lamp", "cellar-container"));
        lamp.setOrdersData(TestSupporter.createCommandProvider("chain", command));

        assertThat(LocationUsageTracker.findLocationUsages(adventure, "cellar")).hasSize(1);
    }

    @Test
    void anUnplacedItemsCommand_isAUsage() {
        ItemData ghost = TestSupporter.createItem("ghost", "ghost", vocabulary);
        ghost.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(movePlayerToCellar())));
        TestSupporter.addUnplaced(adventure, ghost);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains("Item 'a ghost' (not placed)")
                                                                      .doesNotContain("null"));
    }
}
