package com.pdg.adventure.view.workflow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.item.ItemUsageTracker;
import com.pdg.adventure.view.message.MessageUsageTracker;
import com.pdg.adventure.view.support.ActionScanner;

/** Sub-workflow entries count in the usage checks, and a table knows who calls it. */
class SubWorkflowUsageTrackerTest {

    private static final String WIZARD_ENTRY = "Sub-workflow 'wizard' entry";

    private VocabularyData vocabulary;
    private AdventureData adventure;
    private LocationData hall;
    private CommandData wave;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        ItemData wand = TestSupporter.createItem("wand", "wand", vocabulary);
        hall = TestSupporter.createLocation("hall", wand);
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);

        wave = command("wave");
        MessageActionData message = new MessageActionData();
        message.setMessageId("sparks");
        wave.addAction(message);
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId("wand");
        wave.getPreConditions().add(carried);

        table("wizard", "wizard", wave);
    }

    @Test
    void aMessageShownByASubWorkflowEntry_isUsed() {
        assertThat(MessageUsageTracker.countMessageUsages(adventure, "sparks")).isEqualTo(1);
        assertThat(MessageUsageTracker.findMessageUsages(adventure, "sparks")).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText())
                        .isEqualTo("Message Action: " + WIZARD_ENTRY + " | Command: wave|| | Action #1"));
    }

    @Test
    void anItemNamedByASubWorkflowEntry_isUsed() {
        assertThat(ItemUsageTracker.findItemUsagesExcludingLocationContainers(adventure, "wand")).singleElement()
                .satisfies(usage -> assertThat(usage.getDisplayText())
                        .isEqualTo("Carried Condition: " + WIZARD_ENTRY + " | Command: wave|| | Condition #1"));
    }

    @Test
    void aSubWorkflowCommand_knowsItsTableByNameAndById() {
        table("t1", "cellar", command("dig"));

        assertThat(ActionScanner.scanCommands(adventure))
                .extracting(scanned -> scanned.origin().source(), scanned -> scanned.origin().subWorkflowId())
                .containsExactly(tuple(WIZARD_ENTRY, "wizard"), tuple("Sub-workflow 'cellar' entry", "t1"));
    }

    @Test
    void theCallersOfATable_areListed_butNotItsOwnEntries() {
        wave.addAction(call("wizard"));
        adventure.getWorkflowData().getCommands().add(calling("rest", "wizard"));
        hall.setCommandProviderData(TestSupporter.createCommandProvider("chain", calling("read", "wizard")));
        table("spell", "spell", calling("cast", "wizard"));

        assertThat(SubWorkflowUsageTracker.findCallers(adventure, "wizard"))
                .extracting(SubWorkflowUsageTracker.SubWorkflowUsage::getDisplayText)
                .containsExactlyInAnyOrder("Workflow II entry | Command: rest||",
                                           "Location 'hall' | Command: read||",
                                           "Sub-workflow 'spell' entry | Command: cast||");
    }

    @Test
    void aCallerWithoutWords_isNamedByItsActions() {
        CommandData wordless = new CommandData();
        MessageActionData message = new MessageActionData();
        message.setMessageId("greeting");
        wordless.addAction(message);
        wordless.addAction(call("wizard"));
        adventure.getWorkflowData().getCommands().add(wordless);

        assertThat(SubWorkflowUsageTracker.findCallers(adventure, "wizard"))
                .extracting(SubWorkflowUsageTracker.SubWorkflowUsage::getDisplayText)
                .containsExactly("Workflow II entry | Command: (no words): MESSAGE greeting, CALL wizard");
    }

    @Test
    void aCallerThatBelongsToALocation_namesIt() {
        ItemData lever = TestSupporter.createItem("lever", "lever", vocabulary);
        lever.setCommandProviderData(TestSupporter.createCommandProvider("chain", calling("pull", "wizard")));
        hall.getItemContainerData().getItems().add(lever);

        assertThat(SubWorkflowUsageTracker.findCallers(adventure, "wizard"))
                .extracting(SubWorkflowUsageTracker.SubWorkflowUsage::getDisplayText)
                .containsExactly("Item 'a lever' in 'hall' | Command: pull||");
    }

    @Test
    void aCallingLocationWithoutADescription_isNamedByItsId() {
        hall.setDescriptionData(null);
        hall.setCommandProviderData(TestSupporter.createCommandProvider("chain", calling("read", "wizard")));

        assertThat(SubWorkflowUsageTracker.findCallers(adventure, "wizard"))
                .extracting(SubWorkflowUsageTracker.SubWorkflowUsage::getDisplayText)
                .containsExactly("Location 'hall' | Command: read||");
    }

    @Test
    void aCallOfAnotherTable_isNoCaller() {
        adventure.getWorkflowData().getCommands().add(calling("rest", "spell"));

        assertThat(SubWorkflowUsageTracker.findCallers(adventure, "wizard")).isEmpty();
    }

    @Test
    void thereAreNoCallers_withoutAnAdventureOrATable() {
        assertThat(SubWorkflowUsageTracker.findCallers(null, "wizard")).isEmpty();
        assertThat(SubWorkflowUsageTracker.findCallers(adventure, null)).isEmpty();
    }

    private SubWorkflowData table(String anId, String aName, CommandData anEntry) {
        SubWorkflowData table = new SubWorkflowData();
        table.setId(anId);
        table.setName(aName);
        table.getCommands().add(anEntry);
        adventure.getWorkflowData().getSubWorkflows().add(table);
        return table;
    }

    private static CommandData command(String aVerb) {
        return new CommandData(new CommandDescriptionData(new Word(aVerb, Word.Type.VERB), null, null));
    }

    private static CommandData calling(String aVerb, String aSubWorkflowId) {
        CommandData command = command(aVerb);
        command.addAction(call(aSubWorkflowId));
        return command;
    }

    private static CallActionData call(String aSubWorkflowId) {
        CallActionData call = new CallActionData();
        call.setSubWorkflowId(aSubWorkflowId);
        return call;
    }
}
