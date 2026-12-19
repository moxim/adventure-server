package com.pdg.adventure.view.vocabulary;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** Every place a word can be used counts, not only the locations and what lies in them. */
class WordUsageTrackerPlacesTest {

    private VocabularyData vocabulary;
    private AdventureData adventure;
    private LocationData hall;
    private Word sword;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        sword = new Word("sword", Word.Type.NOUN);
        hall = TestSupporter.createLocation("hall");
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
    }

    @Test
    void aWorkflowCommandsWord_isAUsage() {
        adventure.getWorkflowData().getInterceptorCommands().add(commandUsing(sword));

        assertThat(usages()).singleElement().satisfies(usage -> {
            assertThat(usage.usageType).isEqualTo("Noun in Command");
            assertThat(usage.itemType).isEqualTo("Response");
        });
    }

    @ParameterizedTest
    @CsvSource({"WORKFLOW_TWO, Workflow II entry", "WORKFLOW_ONE, Workflow I entry"})
    void otherWorkflowListsAreChecked(String aTable, String anExpectedType) {
        List<CommandData> table = aTable.equals("WORKFLOW_TWO") ? adventure.getWorkflowData().getCommands()
                                                          : adventure.getWorkflowData().getWorkflowOne();
        table.add(commandUsing(sword));

        assertThat(usages()).singleElement().satisfies(usage -> assertThat(usage.itemType).isEqualTo(anExpectedType));
    }

    @Test
    void aSubWorkflowEntrysWord_isAUsage() {
        SubWorkflowData wizard = new SubWorkflowData();
        wizard.setName("wizard");
        wizard.getCommands().add(commandUsing(sword));
        wizard.getCommands().add(commandWithCondition(conditionNaming("NOUN2", "sword")));
        adventure.getWorkflowData().getSubWorkflows().add(wizard);

        assertThat(usages()).extracting(usage -> usage.usageType, usage -> usage.itemType)
                            .containsExactly(tuple("Noun in Command", "Sub-workflow 'wizard' entry"),
                                             tuple("Noun2 Condition", "Sub-workflow 'wizard' entry"));
    }

    @Test
    void aSubWorkflowEntrysVerb_isAUsage() {
        Word wave = new Word("wave", Word.Type.VERB);
        SubWorkflowData wizard = new SubWorkflowData();
        wizard.setName("wizard");
        wizard.getCommands().add(new CommandData(new CommandDescriptionData(wave, null, null)));
        adventure.getWorkflowData().getSubWorkflows().add(wizard);

        assertThat(new WordUsageTracker(adventure, vocabulary).getAllWordUsages(wave)).singleElement()
                .satisfies(usage -> {
                    assertThat(usage.usageType).isEqualTo("Verb in Command");
                    assertThat(usage.itemType).isEqualTo("Sub-workflow 'wizard' entry");
                    assertThat(usage.itemId).isEqualTo("wave||");
                });
    }

    @Test
    void aPocketItemsCommandAndDescription_areUsages() {
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);
        coin.getDescriptionData().setAdjective(sword);
        coin.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandUsing(sword)));
        adventure.getPlayerPocket().getItems().add(coin);

        assertThat(usages()).extracting(usage -> usage.usageType)
                            .containsExactlyInAnyOrder("Adjective", "Noun in Command");
        assertThat(usages()).extracting(usage -> usage.itemId).containsOnly("coin");
    }

    @Test
    void anItemNestedInAContainer_isChecked() {
        ItemContainerData chest = new ItemContainerData("hall");
        chest.setId("chest");
        ItemData ring = new ItemData();
        ring.setId("ring");
        DescriptionData description = new DescriptionData();
        description.setNoun(sword);
        ring.setDescriptionData(description);
        ring.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandUsing(sword)));
        chest.getItems().add(ring);
        hall.getItemContainerData().getItems().add(chest);

        assertThat(usages()).extracting(usage -> usage.usageType)
                            .containsExactlyInAnyOrder("Noun", "Noun in Command");
    }

    @Test
    void aDirectionCommandOnTheWayToElsewhere_isStillFound() {
        DirectionData direction = new DirectionData();
        direction.setId("dir-1");
        direction.setCommandData(commandUsing(sword));
        hall.getDirectionsData().add(direction);

        assertThat(usages()).singleElement().satisfies(usage -> assertThat(usage.itemType).isEqualTo("Direction"));
    }

    @ParameterizedTest
    @CsvSource({"NOUN, NOUN2, Noun2 Condition", "ADJECTIVE, ADJECTIVE2, Adjective2 Condition",
                "PREPOSITION, PREPOSITION, Preposition Condition", "ADVERB, ADVERB, Adverb Condition"})
    void aConditionNamingTheWord_isAUsage(Word.Type aWordType, String aCondition, String anExpectedType) {
        Word word = new Word("gently", aWordType);
        adventure.getWorkflowData().getCommands().add(commandWithCondition(conditionNaming(aCondition, "gently")));

        assertThat(new WordUsageTracker(adventure, vocabulary).getAllWordUsages(word)).singleElement()
                .satisfies(usage -> {
                    assertThat(usage.usageType).isEqualTo(anExpectedType);
                    assertThat(usage.itemType).isEqualTo("Workflow II entry");
                });
    }

    @Test
    void aConditionInsideNot_isAUsage() {
        NotConditionData not = new NotConditionData();
        not.setPreCondition(conditionNaming("NOUN2", "sword"));
        adventure.getWorkflowData().getCommands().add(commandWithCondition(not));

        assertThat(usages()).singleElement()
                .satisfies(usage -> assertThat(usage.usageType).isEqualTo("Noun2 Condition"));
    }

    @Test
    void aConditionWithTheSameTextButAnotherWordType_isNoUsage() {
        adventure.getWorkflowData().getCommands().add(commandWithCondition(conditionNaming("ADVERB", "sword")));

        assertThat(usages()).isEmpty();
    }

    @Test
    void theConditionsTextIsComparedIgnoringCase() {
        adventure.getWorkflowData().getCommands().add(commandWithCondition(conditionNaming("NOUN2", "Sword")));

        assertThat(usages()).hasSize(1);
    }

    private List<WordUsage> usages() {
        return new WordUsageTracker(adventure, vocabulary).getAllWordUsages(sword);
    }

    private CommandData commandUsing(Word aNoun) {
        CommandData command = new CommandData(new CommandDescriptionData(null, null, aNoun));
        command.setId("command");
        return command;
    }

    private CommandData commandWithCondition(PreConditionData aCondition) {
        CommandData command = new CommandData(new CommandDescriptionData());
        command.getPreConditions().add(aCondition);
        return command;
    }

    private static PreConditionData conditionNaming(String aKind, String aText) {
        return switch (aKind) {
            case "NOUN2" -> {
                Noun2ConditionData condition = new Noun2ConditionData();
                condition.setNoun2Text(aText);
                yield condition;
            }
            case "ADJECTIVE2" -> {
                Adjective2ConditionData condition = new Adjective2ConditionData();
                condition.setAdjective2Text(aText);
                yield condition;
            }
            case "PREPOSITION" -> {
                PrepositionConditionData condition = new PrepositionConditionData();
                condition.setPrepositionText(aText);
                yield condition;
            }
            default -> {
                AdverbConditionData condition = new AdverbConditionData();
                condition.setAdverbText(aText);
                yield condition;
            }
        };
    }

    @Test
    void theNounOfAHeldThing_isUsed() {
        ItemContainerData cat = new ItemContainerData("cat");
        ItemData held = new ItemData();
        held.getDescriptionData().setNoun(sword);
        cat.getItems().add(held);
        hall.getItemContainerData().getItems().add(cat);

        assertThat(usages()).hasSize(1);
    }
    @ParameterizedTest
    @CsvSource({"Location, Locations", "Item, Items", "Response, Responses", "Workflow I entry, Workflow I entries",
                "Workflow II entry, Workflow II entries",
                "Sub-workflow 'wizard' entry, Sub-workflow 'wizard' entries"})
    void aKindOfPlace_hasAPlural(String aType, String anExpectedPlural) {
        assertThat(WordUsageTracker.plural(aType)).isEqualTo(anExpectedPlural);
    }

    @Test
    void anUnplacedItemsCommandAndDescription_areUsages() {
        ItemData ghost = TestSupporter.createItem("ghost", "ghost", vocabulary);
        ghost.getDescriptionData().setAdjective(sword);
        ghost.setCommandProviderData(TestSupporter.createCommandProvider("chain", commandUsing(sword)));
        TestSupporter.addUnplaced(adventure, ghost);

        assertThat(usages()).extracting(usage -> usage.usageType, usage -> usage.itemType, usage -> usage.itemId)
                            .containsExactlyInAnyOrder(tuple("Adjective", "Item", "ghost"),
                                                       tuple("Noun in Command", "Item", "ghost"));
    }
}
