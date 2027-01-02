package com.pdg.adventure.view.message;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.model.action.MesActionData;
import com.pdg.adventure.server.testhelper.TestSupporter;

class MessageUsageTrackerTest {

    private AdventureData adventureData;

    @BeforeEach
    void setUp() {
        adventureData = new AdventureData();
        adventureData.setLocationData(new HashMap<>());
    }

    @Test
    void findMessageUsages_shouldReturnEmpty_whenAdventureDataIsNull() {
        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(null, "test_msg");

        // Then
        assertThat(usages).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "test_msg"})
    @NullSource
    void findMessageUsages_shouldReturnEmpty_whenMessageIdIsNull(String argMessageId) {
        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData,
                                                                                              argMessageId);

        // Then
        assertThat(usages).isEmpty();
    }

    @Test
    void findMessageUsages_shouldFindUsageInPrimaryAction() {
        // Given
        String messageId = "welcome_msg";
        LocationData location = createLocationWithMessage("loc1", "Hall", "get key", messageId);
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, messageId);

        // Then
        assertThat(usages).hasSize(1);
        MessageUsageTracker.MessageUsage usage = usages.getFirst();
        assertThat(usage.locationId()).isEqualTo("loc1");
        assertThat(usage.locationDescription()).isEqualTo("Hall");
        assertThat(usage.commandSpecification()).isEqualTo("get key||");
        assertThat(usage.actionType()).isEqualTo("Message Action");
        assertThat(usage.context()).isEqualTo("Action #1");
    }

    @Test
    void findMessageUsages_shouldFindMultipleUsagesInSameLocation() {
        // Given
        String messageId = "door_msg";
        LocationData location = createLocationWithMultipleMessages("loc1", "Room", messageId);
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, messageId);

        // Then
        assertThat(usages).hasSize(3); // Primary + 2 follow-ups
    }

    @Test
    void findMessageUsages_shouldFindUsagesAcrossMultipleLocations() {
        // Given
        String messageId = "common_msg";
        LocationData location1 = createLocationWithMessage("loc1", "Hall", "open door", messageId);
        LocationData location2 = createLocationWithMessage("loc2", "Kitchen", "use key", messageId);
        adventureData.getLocationData().put("loc1", location1);
        adventureData.getLocationData().put("loc2", location2);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, messageId);

        // Then
        assertThat(usages).hasSize(2);
        assertThat(usages).extracting(MessageUsageTracker.MessageUsage::locationId)
                          .containsExactlyInAnyOrder("loc1", "loc2");
    }

    @Test
    void findMessageUsages_shouldNotFindDifferentMessageId() {
        // Given
        LocationData location = createLocationWithMessage("loc1", "Hall", "get key", "different_msg");
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData,
                                                                                              "target_msg");

        // Then
        assertThat(usages).isEmpty();
    }

    @Test
    void findMessageUsages_shouldHandleLocationWithoutDescription() {
        // Given
        String messageId = "test_msg";
        LocationData location = createLocationWithMessage("loc1", null, "look around", messageId);
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, messageId);

        // Then
        assertThat(usages).hasSize(1);
        assertThat(usages.getFirst().locationDescription()).isEqualTo("loc1");
        assertThat(usages.getFirst().locationId()).isEqualTo("loc1");
        assertThat(usages.getFirst().commandSpecification()).isEqualTo("look around||");
    }

    @Test
    void countMessageUsages_shouldReturnZero_whenNoUsages() {
        // When
        int count = MessageUsageTracker.countMessageUsages(adventureData, "unused_msg");

        // Then
        assertThat(count).isZero();
    }

    @Test
    void countMessageUsages_shouldReturnCorrectCount() {
        // Given
        String messageId = "counted_msg";
        LocationData location = createLocationWithMultipleMessages("loc1", "Room", messageId);
        adventureData.getLocationData().put("loc1", location);

        // When
        int count = MessageUsageTracker.countMessageUsages(adventureData, messageId);

        // Then
        assertThat(count).isEqualTo(3);
    }

    @Test
    void isMessageUsed_shouldReturnFalse_whenNotUsed() {
        // When
        boolean isUsed = MessageUsageTracker.isMessageUsed(adventureData, "unused_msg");

        // Then
        assertThat(isUsed).isFalse();
    }

    @Test
    void isMessageUsed_shouldReturnTrue_whenUsed() {
        // Given
        String messageId = "used_msg";
        LocationData location = createLocationWithMessage("loc1", "Hall", "test", messageId);
        adventureData.getLocationData().put("loc1", location);

        // When
        boolean isUsed = MessageUsageTracker.isMessageUsed(adventureData, messageId);

        // Then
        assertThat(isUsed).isTrue();
    }

    @Test
    void messageUsage_getDisplayText_shouldFormatCorrectly() {
        // Given
        MessageUsageTracker.MessageUsage usage = new MessageUsageTracker.MessageUsage(
                "loc123",
                "Great Hall",
                "open door",
                "Message Action",
                "Primary Action"
        );

        // When
        String displayText = usage.getDisplayText();

        // Then - the type first, as in the item and variable usage dialogs
        assertThat(displayText).isEqualTo("Message Action: In 'Great Hall' | Command: open door | Primary Action");
    }

    @Test
    void messageUsage_getDisplayText_shouldUseLocationId_whenDescriptionIsNull() {
        // Given
        MessageUsageTracker.MessageUsage usage = new MessageUsageTracker.MessageUsage(
                "loc123",
                null,
                "open door",
                "Message Action",
                "Primary Action"
        );

        // When
        String displayText = usage.getDisplayText();

        // Then
        assertThat(displayText).contains("loc123");
        assertThat(displayText).contains("open door");
    }

    // --- Sources other than a location's own commands: items, directions, pocket, workflow ---

    @Test
    void findMessageUsages_shouldFindUsageInCommandOfItemInLocation() {
        // Given
        ItemData key = itemNamed("brass key", commandWithMessage("unlock", "msg"));
        LocationData location = locationNamed("loc1", "Hall");
        location.getItemContainerData().getItems().add(key);
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).singleElement().satisfies(usage -> {
            assertThat(usage.source()).isEqualTo("Item 'brass key'");
            assertThat(usage.locationId()).isEqualTo("loc1");
            assertThat(usage.commandSpecification()).isEqualTo("unlock||");
            assertThat(usage.getDisplayText()).isEqualTo("Message Action: Item 'brass key' in 'Hall' | Command: unlock|| | Action #1");
        });
    }

    @Test
    void findMessageUsages_shouldFindUsageInItemNestedInAContainer() {
        // Given
        ItemContainerData chest = new ItemContainerData("chest");
        chest.getItems().add(itemNamed("gem", commandWithMessage("polish", "msg")));
        LocationData location = locationNamed("loc1", "Hall");
        location.getItemContainerData().getItems().add(chest);
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).extracting(MessageUsageTracker.MessageUsage::source).containsExactly("Item 'gem'");
    }

    @Test
    void findMessageUsages_shouldFindUsageInItemCarriedInThePocket() {
        // Given
        adventureData.getPlayerPocket().getItems().add(itemNamed("torch", commandWithMessage("light", "msg")));

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).singleElement().satisfies(usage -> {
            assertThat(usage.source()).isEqualTo("Item 'torch' (in pocket)");
            assertThat(usage.getDisplayText()).isEqualTo("Message Action: Item 'torch' (in pocket) | Command: light|| | Action #1");
        });
    }

    @Test
    void findMessageUsages_shouldNameAnItemWithoutDescriptionByItsId() {
        // Given
        ItemData nameless = new ItemData();
        nameless.setId("item-42");
        nameless.getCommandProviderData().add(commandWithMessage("use", "msg"));
        adventureData.getPlayerPocket().getItems().add(nameless);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).extracting(MessageUsageTracker.MessageUsage::source)
                          .containsExactly("Item 'item-42' (in pocket)");
    }

    @Test
    void findMessageUsages_shouldCountAnItemSharedByTwoPlacesOnlyOnce() {
        // Given
        ItemData shared = itemNamed("lamp", commandWithMessage("light", "msg"));
        LocationData location = locationNamed("loc1", "Hall");
        location.getItemContainerData().getItems().add(shared);
        adventureData.getLocationData().put("loc1", location);
        adventureData.getPlayerPocket().getItems().add(shared);

        // When
        int count = MessageUsageTracker.countMessageUsages(adventureData, "msg");

        // Then
        assertThat(count).isEqualTo(1);
    }

    @Test
    void findMessageUsages_shouldSkipUnresolvedItemsAndMissingPocket() {
        // Given
        LocationData location = locationNamed("loc1", "Hall");
        location.getItemContainerData().getItems().add(null);
        adventureData.getLocationData().put("loc1", location);
        adventureData.setPlayerPocket(null);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).isEmpty();
    }

    @Test
    void findMessageUsages_shouldFindUsageInDirectionCommand() {
        // Given
        DirectionData north = new DirectionData();
        north.getDescriptionData().setShortDescription("north");
        north.setCommandData(commandWithMessage("go north", "msg"));
        LocationData location = locationNamed("loc1", "Hall");
        location.getDirectionsData().add(north);
        adventureData.getLocationData().put("loc1", location);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).singleElement().satisfies(usage -> {
            assertThat(usage.source()).isEqualTo("Direction 'north'");
            assertThat(usage.locationId()).isEqualTo("loc1");
            assertThat(usage.getDisplayText()).isEqualTo("Message Action: Direction 'north' in 'Hall' | Command: go north|| | Action #1");
        });
    }

    @Test
    void findMessageUsages_shouldFindUsageInEachOfTheThreeWorkflowLists() {
        // Given
        WorkflowData workflow = new WorkflowData();
        workflow.getCommands().add(commandWithMessage("tick", "msg"));
        workflow.getInterceptorCommands().add(commandWithMessage("shiver", "msg"));
        workflow.getWorkflowOne().add(commandWithMessage("welcome", "msg"));
        workflow.getWorkflowOne().add(commandWithMessage("other", "different_msg"));
        adventureData.setWorkflowData(workflow);

        // When
        List<MessageUsageTracker.MessageUsage> usages = MessageUsageTracker.findMessageUsages(adventureData, "msg");

        // Then
        assertThat(usages).extracting(MessageUsageTracker.MessageUsage::source)
                          .containsExactly("Workflow II entry", "Response", "Workflow I entry");
        assertThat(usages.get(2).getDisplayText()).isEqualTo("Message Action: Workflow I entry | Command: welcome|| | Action #1");
    }

    @Test
    void isMessageUsed_shouldBeTrueForAMessageUsedOnlyInTheWorkflow() {
        // Given
        WorkflowData workflow = new WorkflowData();
        workflow.getCommands().add(commandWithMessage("tick", "workflow_only"));
        adventureData.setWorkflowData(workflow);

        // Then: deleting such a message must be refused just like any other referenced one
        assertThat(MessageUsageTracker.isMessageUsed(adventureData, "workflow_only")).isTrue();
    }

    // Helper methods

    private static CommandData commandWithMessage(String verb, String messageId) {
        CommandData command = new CommandData(new CommandDescriptionData(new Word(verb, Word.Type.VERB), null, null));
        MessageActionData action = new MessageActionData();
        action.setMessageId(messageId);
        command.addAction(action);
        return command;
    }

    private static ItemData itemNamed(String name, CommandData command) {
        ItemData item = new ItemData();
        item.getDescriptionData().setShortDescription(name);
        item.getCommandProviderData().add(command);
        return item;
    }

    private static LocationData locationNamed(String id, String description) {
        LocationData location = new LocationData();
        location.setId(id);
        location.getDescriptionData().setShortDescription(description);
        location.setItemContainerData(new ItemContainerData("floor"));
        return location;
    }

    private LocationData createLocationWithMessage(String locationId, String description,
                                                   String commandSpec, String messageId) {
        LocationData location = new LocationData();
        location.setId(locationId);

        if (description != null) {
            DescriptionData descData = new DescriptionData();
            descData.setShortDescription(description);
            location.setDescriptionData(descData);
        }

        CommandProviderData commandProvider = new CommandProviderData();
        Map<String, CommandChainData> commands = new HashMap<>();

        CommandChainData commandChain = new CommandChainData();
        CommandData command = new CommandData(new CommandDescriptionData(new Word(commandSpec, Word.Type.VERB), null,
                                                                          null));

        MessageActionData messageAction = new MessageActionData();
        messageAction.setMessageId(messageId);
        command.addAction(messageAction);

        commandChain.getCommands().add(command);
        commands.put(commandChain.getId(), commandChain);
        commandProvider.setAvailableCommands(commands);

        location.setCommandProviderData(commandProvider);
        return location;
    }

    private LocationData createLocationWithMultipleMessages(String locationId, String description, String messageId) {
        LocationData location = new LocationData();
        location.setId(locationId);

        DescriptionData descData = new DescriptionData();
        descData.setShortDescription(description);
        location.setDescriptionData(descData);

        CommandProviderData commandProvider = new CommandProviderData();
        Map<String, CommandChainData> commands = new HashMap<>();

        CommandChainData commandChain = new CommandChainData();
        CommandData command = new CommandData();

        // Action #1: primary action
        MessageActionData primaryAction = new MessageActionData();
        primaryAction.setMessageId(messageId);
        command.addAction(primaryAction);

        // Action #2 and #3: follow-up actions
        MessageActionData followUp1 = new MessageActionData();
        followUp1.setMessageId(messageId);
        MessageActionData followUp2 = new MessageActionData();
        followUp2.setMessageId(messageId);
        command.addAction(followUp1);
        command.addAction(followUp2);

        commandChain.getCommands().add(command);
        commands.put(commandChain.getId(), commandChain);
        commandProvider.setAvailableCommands(commands);

        location.setCommandProviderData(commandProvider);
        return location;
    }

    @Test
    void countsAMsgAction() {
        CommandData command = new CommandData(new CommandDescriptionData(new Word("tick", Word.Type.VERB), null, null));
        MesActionData msg = new MesActionData();
        msg.setMessageId("m1");
        command.addAction(msg);
        WorkflowData workflow = new WorkflowData();
        workflow.getCommands().add(command);
        adventureData.setWorkflowData(workflow);

        assertThat(MessageUsageTracker.findMessageUsages(adventureData, "m1")).singleElement()
                .satisfies(usage -> {
                    assertThat(usage.actionType()).isEqualTo("Msg Action");
                    assertThat(usage.context()).isEqualTo("Action #1");
                    assertThat(usage.getDisplayText()).isEqualTo("Msg Action: Workflow II entry | Command: tick|| | Action #1");
                });
    }

    @Test
    void anUnplacedItemsCommand_isAUsage() {
        TestSupporter.addUnplaced(adventureData, itemNamed("ghost", commandWithMessage("haunt", "msg")));

        assertThat(MessageUsageTracker.findMessageUsages(adventureData, "msg"))
                .extracting(MessageUsageTracker.MessageUsage::source).containsExactly("Item 'ghost' (not placed)");
    }
}
