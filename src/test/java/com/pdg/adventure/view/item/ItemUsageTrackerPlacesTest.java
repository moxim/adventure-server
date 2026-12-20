package com.pdg.adventure.view.item;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.DescribeActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** Every place a command can live counts as a use of an item, except the item's own commands. */
class ItemUsageTrackerPlacesTest {

    private VocabularyData vocabulary;
    private ItemData lamp;
    private ItemData box;
    private LocationData hall;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        box = TestSupporter.createItem("box", "box", vocabulary);
        hall = TestSupporter.createLocation("hall", lamp, box);
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
    }

    @Test
    void anotherItemsCommand_isAUsage() {
        box.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(moveLamp())));

        assertThat(blockingUsages()).singleElement().satisfies(usage -> {
            assertThat(usage.getUsageType()).isEqualTo("Move Item Action");
            assertThat(usage.getDisplayText()).contains("Item 'a box' in 'hall'", "Action #1");
        });
    }

    @Test
    void aPocketItemsCommand_isAUsage() {
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(moveLamp())));
        adventure.getPlayerPocket().getItems().add(coin);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains("Item 'a coin' (in pocket)")
                                                                      .doesNotContain("null"));
    }

    @ParameterizedTest
    @CsvSource({"WORKFLOW_TWO, Workflow II entry", "RESPONSE, Response", "WORKFLOW_ONE, Workflow I entry"})
    void aWorkflowCommand_isAUsage(String aTable, String anExpectedSource) {
        WorkflowData workflow = adventure.getWorkflowData();
        List<CommandData> table = switch (aTable) {
            case "WORKFLOW_TWO" -> workflow.getCommands();
            case "RESPONSE" -> workflow.getInterceptorCommands();
            default -> workflow.getWorkflowOne();
        };
        table.add(commandWith(moveLamp()));

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains(anExpectedSource)
                                                                      .doesNotContain("null"));
    }

    @Test
    void aDirectionsCommand_isAUsage() {
        DirectionData direction = new DirectionData();
        direction.setCommandData(commandWith(moveLamp()));
        hall.getDirectionsData().add(direction);

        assertThat(blockingUsages()).hasSize(1);
    }

    @Test
    void describingTheItem_isAUsage() {
        DescribeActionData describe = new DescribeActionData();
        describe.setTargetId("lamp");
        adventure.getWorkflowData().getInterceptorCommands().add(commandWith(describe));

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Describe Action"));
    }

    @Test
    void theItemsOwnCommand_doesNotBlockItsDeletion() {
        TakeActionData take = new TakeActionData();
        take.setThingId("lamp");
        lamp.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(take)));

        assertThat(blockingUsages()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"CARRIED, Carried Condition", "HERE, Here Condition", "WORN, Worn Condition",
                "ITEM_AT, Item At Condition"})
    void aPreconditionNamingTheItem_isAUsage(String aKind, String anExpectedType) {
        box.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWithCondition(
                conditionNaming(aKind, "lamp"))));

        assertThat(blockingUsages()).singleElement().satisfies(usage -> {
            assertThat(usage.getUsageType()).isEqualTo(anExpectedType);
            assertThat(usage.getDisplayText()).contains("Item 'a box' in 'hall'", "Condition #1")
                                              .doesNotContain("null");
        });
    }

    @Test
    void aPreconditionInsideNot_isAUsage() {
        NotConditionData not = new NotConditionData();
        not.setPreCondition(conditionNaming("CARRIED", "lamp"));
        adventure.getWorkflowData().getInterceptorCommands().add(commandWithCondition(not));

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Carried Condition"));
    }

    @Test
    void aPreconditionNamingAnotherItem_isNoUsage() {
        adventure.getWorkflowData().getCommands().add(commandWithCondition(conditionNaming("HERE", "box")));

        assertThat(blockingUsages()).isEmpty();
    }

    @Test
    void theItemsOwnPrecondition_doesNotBlockItsDeletion() {
        lamp.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWithCondition(
                conditionNaming("HERE", "lamp"))));

        assertThat(blockingUsages()).isEmpty();
    }

    private CommandData commandWithCondition(PreConditionData aCondition) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.getPreConditions().add(aCondition);
        return command;
    }

    private static PreConditionData conditionNaming(String aKind, String anItemId) {
        return switch (aKind) {
            case "CARRIED" -> {
                CarriedConditionData condition = new CarriedConditionData();
                condition.setThingId(anItemId);
                yield condition;
            }
            case "HERE" -> {
                HereConditionData condition = new HereConditionData();
                condition.setThingId(anItemId);
                yield condition;
            }
            case "WORN" -> {
                WornConditionData condition = new WornConditionData();
                condition.setThingId(anItemId);
                yield condition;
            }
            default -> {
                ItemAtConditionData condition = new ItemAtConditionData();
                condition.setThingId(anItemId);
                condition.setLocationId("hall");
                yield condition;
            }
        };
    }

    private List<ItemUsageTracker.ItemUsage> blockingUsages() {
        return ItemUsageTracker.findItemUsagesExcludingLocationContainers(adventure, "lamp");
    }

    private CommandData commandWith(ActionData anAction) {
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.addAction(anAction);
        return command;
    }

    private static MoveItemActionData moveLamp() {
        return new MoveItemActionData("lamp", "somewhere");
    }

    @Test
    void aCommandOnAHeldThing_isAUsage() {
        ItemContainerData cat = cat();
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(moveLamp())));
        cat.getItems().add(coin);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains("Item 'a coin'", "hall"));
    }

    @Test
    void movingSomethingIntoAHolder_blocksDeletingTheHolder() {
        cat();
        adventure.getWorkflowData().getCommands().add(commandWith(new MoveItemActionData("box", "cat")));

        assertThat(ItemUsageTracker.findItemUsagesExcludingLocationContainers(adventure, "cat")).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Move Item Action"));
    }

    @Test
    void listingAHoldersContents_isAContentsUsage() {
        cat();
        ListAtActionData listAt = new ListAtActionData();
        listAt.setContainerId("cat");
        adventure.getWorkflowData().getCommands().add(commandWith(listAt));

        assertThat(ItemUsageTracker.findContentsUsages(adventure, "cat")).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("List At Action"));
    }

    @Test
    void repeatingACommandForAHoldersContents_isAContentsUsage() {
        cat();
        DoAllActionData doAll = new DoAllActionData();
        doAll.setScope(DoAllScope.INSIDE);
        doAll.setContainerId("cat");
        adventure.getWorkflowData().getCommands().add(commandWith(doAll));

        assertThat(ItemUsageTracker.findContentsUsages(adventure, "cat")).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("Do All Action"));
    }

    @Test
    void takingSomethingOutOfAHolder_isAContentsUsage() {
        cat();
        AutoTake2ActionData takeOut = new AutoTake2ActionData();
        takeOut.setContainerId("cat");
        adventure.getWorkflowData().getCommands().add(commandWith(takeOut));

        assertThat(ItemUsageTracker.findContentsUsages(adventure, "cat")).singleElement()
                .satisfies(usage -> assertThat(usage.getUsageType()).isEqualTo("AutoTake2 Action"));
    }

    @Test
    void theHoldersOwnCommandNamingItsContents_isAContentsUsageButDoesNotBlockDeletion() {
        ItemContainerData cat = cat();
        cat.setCommandProviderData(TestSupporter.createCommandProvider("chain",
                commandWith(new MoveItemActionData("box", "cat"))));

        assertThat(ItemUsageTracker.findContentsUsages(adventure, "cat")).hasSize(1);
        assertThat(ItemUsageTracker.findItemUsagesExcludingLocationContainers(adventure, "cat")).isEmpty();
    }

    private ItemContainerData cat() {
        ItemContainerData cat = new ItemContainerData("cat");
        TestSupporter.createItem("cat", "cat", vocabulary).copyAttributesTo(cat);
        hall.getItemContainerData().getItems().add(cat);
        return cat;
    }

    @Test
    void anOrderNamingAThing_isAUsage() {
        box.setOrdersData(TestSupporter.createCommandProvider("chain", commandWith(moveLamp())));

        assertThat(blockingUsages()).singleElement().satisfies(usage -> assertThat(usage.getDisplayText())
                .contains("Item 'a box' order in 'hall'", "Action #1"));
    }

    @Test
    void aThingsOwnOrders_doNotBlockDeletingIt() {
        lamp.setOrdersData(TestSupporter.createCommandProvider("chain", commandWith(moveLamp())));

        assertThat(blockingUsages()).isEmpty();
    }

    @Test
    void anUnplacedItemsCommand_isAUsage() {
        ItemData ghost = TestSupporter.createItem("ghost", "ghost", vocabulary);
        ghost.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandWith(moveLamp())));
        TestSupporter.addUnplaced(adventure, ghost);

        assertThat(blockingUsages()).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText()).contains("Item 'a ghost' (not placed)")
                                                                      .doesNotContain("null"));
    }
}
