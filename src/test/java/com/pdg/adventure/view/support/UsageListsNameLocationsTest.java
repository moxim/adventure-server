package com.pdg.adventure.view.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.*;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.item.ItemUsageTracker;
import com.pdg.adventure.view.location.LocationUsageTracker;
import com.pdg.adventure.view.message.MessageUsageTracker;
import com.pdg.adventure.view.picture.PictureUsageTracker;
import com.pdg.adventure.view.sound.SoundUsageTracker;
import com.pdg.adventure.view.variable.VariableUsageTracker;
import com.pdg.adventure.view.workflow.SubWorkflowUsageTracker;

/**
 * A usage list names a location by its short description, or by adjective and noun, and only without any by its id. An
 * exit without a description is named by the words that lead through it.
 */
class UsageListsNameLocationsTest {

    private final VocabularyData vocabulary = new VocabularyData();
    private final SubWorkflowData table = new SubWorkflowData();
    private final DirectionData exit = new DirectionData();
    private LocationData hall;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        ItemData lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        hall = TestSupporter.createLocation("hall-id", lamp);
        hall.setDescriptionData(new DescriptionData());
        hall.setPictureId("picture");
        adventure = TestSupporter.createAdventure("adventure-1", vocabulary, hall,
                                                  TestSupporter.createLocation("garden-id"));
        adventure.getWorkflowData().getSubWorkflows().add(table);

        exit.setDestinationId("garden-id");
        hall.getDirectionsData().add(exit);

        MessageActionData message = new MessageActionData();
        message.setMessageId("message");
        TakeActionData take = new TakeActionData();
        take.setThingId("lamp");
        PictureActionData picture = new PictureActionData();
        picture.setPictureId("picture");
        PlayActionData play = new PlayActionData();
        play.setSoundId("sound");
        CallActionData call = new CallActionData();
        call.setSubWorkflowId(table.getId());
        MovePlayerActionData move = new MovePlayerActionData();
        move.setLocationId("garden-id");
        CommandData command = new CommandData(new CommandDescriptionData("wait||"));
        for (ActionData action : List.of(message, take, picture, play, call, move,
                                         new SetVariableActionData("score", 1))) {
            command.addAction(action);
        }
        hall.getCommandProviderData().add(command);
    }

    @Test
    void withoutAShortDescription_byAdjectiveAndNoun() {
        hall.getDescriptionData().setAdjective(vocabulary.createWord("great", Word.Type.ADJECTIVE));
        hall.getDescriptionData().setNoun(vocabulary.createWord("hall", Word.Type.NOUN));

        assertThat(usagesInTheHall()).hasSize(10).allSatisfy(text -> assertThat(text).contains("'great hall'"));
    }

    @Test
    void withAShortDescription_byThat() {
        hall.getDescriptionData().setNoun(vocabulary.createWord("hall", Word.Type.NOUN));
        hall.getDescriptionData().setShortDescription("the throne room");

        assertThat(usagesInTheHall()).hasSize(10).allSatisfy(text -> assertThat(text).contains("'the throne room'"));
    }

    @Test
    void withoutAnyDescription_byItsId() {
        assertThat(usagesInTheHall()).hasSize(10).allSatisfy(text -> assertThat(text).contains("'hall-id'"));
    }

    @Test
    void anExitWithoutADescription_byItsWords() {
        exit.getCommandData().setCommandDescription(new CommandDescriptionData("go||north"));
        addAMessageTo(exit);

        assertThat(exitNames()).hasSize(2).allSatisfy(text -> assertThat(text).contains("Direction 'go north'"));
    }

    @Test
    void anExitWithAShortDescription_byThat() {
        exit.getCommandData().setCommandDescription(new CommandDescriptionData("go||north"));
        exit.getDescriptionData().setShortDescription("the iron gate");
        addAMessageTo(exit);

        assertThat(exitNames()).hasSize(2).allSatisfy(text -> assertThat(text).contains("Direction 'the iron gate'"));
    }

    @Test
    void anExitWithoutAnyWords_isUnknown() {
        addAMessageTo(exit);

        assertThat(exitNames()).hasSize(2).allSatisfy(text -> assertThat(text).contains("Direction 'unknown'"));
    }

    private static void addAMessageTo(DirectionData anExit) {
        MessageActionData message = new MessageActionData();
        message.setMessageId("creak");
        anExit.getCommandData().addAction(message);
    }

    /** As the exit to the garden, and as the place of the command that tells the message. */
    private List<String> exitNames() {
        return Stream.of(LocationUsageTracker.findLocationUsages(adventure, "garden-id"),
                         MessageUsageTracker.findMessageUsages(adventure, "creak"))
                     .flatMap(List::stream).map(TrackedUsage::getDisplayText)
                     .filter(text -> text.contains("Direction '")).toList();
    }

    private List<String> usagesInTheHall() {
        return Stream.of(MessageUsageTracker.findMessageUsages(adventure, "message"),
                         ItemUsageTracker.findItemUsages(adventure, "lamp"),
                         PictureUsageTracker.findPictureUsages(adventure, "picture"),
                         SoundUsageTracker.findSoundUsages(adventure, "sound"),
                         LocationUsageTracker.findLocationUsages(adventure, "garden-id"),
                         VariableUsageTracker.findVariableUsages(adventure, "score"),
                         SubWorkflowUsageTracker.findCallers(adventure, table.getId()))
                     .flatMap(List::stream).map(TrackedUsage::getDisplayText).toList();
    }
}
