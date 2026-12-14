package com.pdg.adventure.view.vocabulary;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.support.ActionScanner;

/** A workflow entry may have no verb; whoever reads the commands of an adventure has to cope with that. */
class VerblessEntryUsageTest {

    @Test
    void anEntryWithoutAVerb_isScanned_andDoesNotDisturbTheSearchForAnotherWord() {
        VocabularyData vocabulary = new VocabularyData();
        AdventureData adventure = TestSupporter.createAdventure("adventure", vocabulary,
                                                                TestSupporter.createLocation("hall"));
        CommandData entry = new CommandData(new CommandDescriptionData("||"));
        adventure.getWorkflowData().getCommands().add(entry);

        assertThat(ActionScanner.scanCommands(adventure))
                .extracting(ActionScanner.ScannedCommand::command)
                .contains(entry);
        assertThat(new WordUsageTracker(adventure, vocabulary)
                           .findWordUsagesInAdventure(new Word("wait", Word.Type.VERB)))
                .isEmpty();
    }
}
