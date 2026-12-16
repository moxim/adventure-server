package com.pdg.adventure.server.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** Saving an adventure stores the words of its vocabulary, so every text that refers to one finds it again. */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class AdventureSaveTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureService adventureService;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        adventureService = TestSupporter.adventureService(mongoTemplate);
    }

    @Test
    void aReloadedAdventure_hasEveryWordItsTextsReferTo() {
        AdventureData adventure = new AdventureData();
        VocabularyData vocabulary = adventure.getVocabularyData();
        Word take = vocabulary.createWord("take", Word.Type.VERB);
        vocabulary.createSynonym("grab", take);

        LocationData cellar = new LocationData();
        cellar.getDescriptionData().setNoun(vocabulary.createWord("cellar", Word.Type.NOUN));
        ItemData lamp = new ItemData();
        lamp.getDescriptionData().setNoun(vocabulary.createWord("lamp", Word.Type.NOUN));
        lamp.getDescriptionData().setAdjective(vocabulary.createWord("brass", Word.Type.ADJECTIVE));
        CommandDescriptionData takeLamp = new CommandDescriptionData();
        takeLamp.setVerb(take);
        takeLamp.setNoun(lamp.getDescriptionData().getNoun());
        lamp.getCommandProviderData().add(new CommandData(takeLamp));
        cellar.getItemContainerData().getItems().add(lamp);
        adventure.getLocationData().put(cellar.getId(), cellar);

        adventureService.saveAdventureData(adventure);

        AdventureData reloaded = adventureService.findAdventureById(adventure.getId()).orElseThrow();
        LocationData reloadedCellar = reloaded.getLocationData().get(cellar.getId());
        ItemData reloadedLamp = reloadedCellar.getItemContainerData().getItems().getFirst();
        CommandDescriptionData reloadedCommand = reloadedLamp.getCommandProviderData().getAvailableCommands().values()
                                                             .iterator().next().getCommands().getFirst()
                                                             .getCommandDescription();
        assertSoftly(softly -> {
            softly.assertThat(reloadedCellar.getDescriptionData().getSafeNoun()).isEqualTo("cellar");
            softly.assertThat(reloadedLamp.getDescriptionData().getSafeNoun()).isEqualTo("lamp");
            softly.assertThat(reloadedLamp.getDescriptionData().getSafeAdjective()).isEqualTo("brass");
            softly.assertThat(reloadedCommand.getVerb().getText()).isEqualTo("take");
            softly.assertThat(reloadedCommand.getSafeNoun()).isEqualTo("lamp");
            softly.assertThat(reloaded.getVocabularyData().findWord("grab").orElseThrow().getSynonym().getId())
                  .isEqualTo(take.getId());
            softly.assertThat(TestSupporter.wordsOutsideVocabulary(reloaded)).isEmpty();
        });
    }
}
