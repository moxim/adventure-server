package com.pdg.adventure.server.storage;

import com.mongodb.DBRef;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.convert.LazyLoadingProxy;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.PictureContentData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.SavedGameData;
import com.pdg.adventure.model.SoundContentData;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.SystemMessageData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.EmbeddedKeys;
import com.pdg.adventure.server.testhelper.TestSupporter;

/**
 * Deleting an adventure must remove every document that belongs to it: words, pictures, sounds and
 * saved games. Locations, containers, items, messages and system messages are part of the
 * adventure document, so they disappear along with it.
 * <p>
 * The service reloads the adventure before it deletes it, so the content of pictures and sounds is behind
 * lazy-loading proxies, just as in production.
 */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class AdventureDeleteTest {

    @BeforeEach
    void cleanDatabase(@Autowired MongoTemplate mongoTemplate) {
        mongoTemplate.getDb().drop();
    }

    @Test
    void deletingAnAdventureRemovesAllItsDocuments(@Autowired MongoTemplate mongoTemplate) {
        // given: an adventure with a location (holding an item), an item in the player's pocket
        // and a message — saved the way the application does
        AdventureData adventure = new AdventureData();
        adventure.setTitle("delete test");

        LocationData location = new LocationData();
        ItemData locationItem = new ItemData();
        location.getItemContainerData().getItems().add(locationItem);
        adventure.getLocationData().put(location.getId(), location);

        ItemData pocketItem = new ItemData();
        adventure.getPlayerPocket().getItems().add(pocketItem);

        MessageData message = new MessageData("greeting", "hello");
        adventure.getMessages().put(message.getId(), message);

        SystemMessageData override = new SystemMessageData("0", "It's pitch black.");
        adventure.getSystemMessages().put(override.getKey(), override);

        TestSupporter.save(mongoTemplate, adventure);

        assertThat(EmbeddedKeys.of(mongoTemplate, adventure.getId()))
                .as("location, its container, its item, pocket, pocket item, list of unplaced items").hasSize(6);

        // when: deleting the same way AdventureService.deleteAdventure does — load fresh, then delete
        AdventureData reloaded = mongoTemplate.findById(adventure.getId(), AdventureData.class);

        // the embedded messages/systemMessages round-trip as plain fields of the adventure
        // document — no lazy DBRef proxy, no risk of a dangling-reference crash on access
        assertSoftly(softly -> {
            softly.assertThat(reloaded.getMessages().get(message.getId())).extracting(MessageData::getText)
                  .as("embedded message survives a save/reload round trip").isEqualTo("hello");
            softly.assertThat(reloaded.getSystemMessages().get("0")).extracting(SystemMessageData::getText)
                  .as("embedded system message override survives a save/reload round trip")
                  .isEqualTo("It's pitch black.");
        });

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        // then: nothing of the adventure may survive
        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.findAll(AdventureData.class))
                  .as("adventures").isEmpty();
            softly.assertThat(mongoTemplate.findAll(VocabularyData.class)).as("vocabularies").isEmpty();
        });
    }

    @Test
    void deletingALocationRemovesItsContainerAndItems(@Autowired MongoTemplate mongoTemplate) {
        AdventureData adventure = TestSupporter.createSampleAdventure("location delete test");
        TestSupporter.save(mongoTemplate, adventure);
        LocationData doomed = adventure.getLocationData().get(adventure.getCurrentLocationId());
        LocationData kept = adventure.getLocationData().values().stream().filter(location -> location != doomed)
                                     .findFirst().orElseThrow();

        // the way LocationsMenuView does it
        adventure.getLocationData().remove(doomed.getId());
        TestSupporter.adventureService(mongoTemplate).saveAdventureData(adventure);

        assertThat(EmbeddedKeys.of(mongoTemplate, adventure.getId())).containsExactlyInAnyOrder(
                "locations/" + kept.getId(), "containers/" + kept.getItemContainerData().getId(),
                "containers/" + adventure.getPlayerPocket().getId(),
                "containers/" + adventure.getUnplacedItems().getId(),
                "items/" + adventure.getPlayerPocket().getItems().getFirst().getId());
    }

    @Test
    void deletingAnAdventureRemovesItsSoundsAndTheirContent(@Autowired MongoTemplate mongoTemplate) {
        // given: an adventure with one sound; the bytes live in their own document
        SoundContentData content = new SoundContentData();
        content.setId("content-1");
        content.setContent(new byte[] {1, 2, 3});
        mongoTemplate.save(content);
        SoundData sound = new SoundData();
        sound.setName("pirate_bay");
        sound.setContent(content);
        mongoTemplate.save(sound);
        AdventureData adventure = new AdventureData();
        adventure.setTitle("sound delete test");
        adventure.getSoundData().put(sound.getId(), sound);
        TestSupporter.save(mongoTemplate, adventure);

        // when: deleting the way AdventureService.deleteAdventure does - reload, then delete
        AdventureData reloaded = mongoTemplate.findById(adventure.getId(), AdventureData.class);
        SoundData reloadedSound = reloaded.getSoundData().get(sound.getId());
        assertThat(reloadedSound.getContent())
                .as("the audio bytes are not loaded together with the adventure").isInstanceOf(LazyLoadingProxy.class);
        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        // then: neither the sound nor its bytes may survive
        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.findAll(AdventureData.class)).as("adventures").isEmpty();
            softly.assertThat(mongoTemplate.findAll(SoundData.class)).as("sounds").isEmpty();
            softly.assertThat(mongoTemplate.findAll(SoundContentData.class)).as("sound content").isEmpty();
        });
    }

    @Test
    void deletingAnAdventureRemovesItsPicturesAndTheirContent(@Autowired MongoTemplate mongoTemplate) {
        // given: an adventure with one picture; the bytes live in their own document
        PictureData picture = TestSupporter.pictureWith(new byte[] {1, 2, 3});
        mongoTemplate.save(picture.getPictureContent());
        mongoTemplate.save(picture);
        AdventureData adventure = new AdventureData();
        adventure.setTitle("picture delete test");
        adventure.getPictureData().put(picture.getId(), picture);
        TestSupporter.save(mongoTemplate, adventure);

        // when: deleting the way AdventureService.deleteAdventure does - reload, then delete
        AdventureData reloaded = mongoTemplate.findById(adventure.getId(), AdventureData.class);
        assertThat(reloaded.getPictureData().get(picture.getId()).getPictureContent())
                .as("the image bytes are not loaded together with the adventure").isInstanceOf(LazyLoadingProxy.class);
        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        // then: neither the picture nor its bytes may survive
        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.findAll(AdventureData.class)).as("adventures").isEmpty();
            softly.assertThat(mongoTemplate.findAll(PictureData.class)).as("pictures").isEmpty();
            softly.assertThat(mongoTemplate.findAll(PictureContentData.class)).as("picture content").isEmpty();
        });
    }

    @Test
    void deletingAnAdventure_leavesAnotherAdventureComplete(@Autowired MongoTemplate mongoTemplate) {
        AdventureData doomed = TestSupporter.createSampleAdventure("doomed");
        AdventureData kept = TestSupporter.createSampleAdventure("kept");
        TestSupporter.save(mongoTemplate, doomed);
        TestSupporter.save(mongoTemplate, kept);
        AdventureService adventureService = TestSupporter.adventureService(mongoTemplate);

        adventureService.deleteAdventure(doomed.getId());

        AdventureData survivor = adventureService.findAdventureById(kept.getId()).orElseThrow();
        assertSoftly(softly -> {
            softly.assertThat(survivor.getLocationData().keySet()).isEqualTo(kept.getLocationData().keySet());
            softly.assertThat(survivor.getPlayerPocket().getItems()).hasSize(1);
            softly.assertThat(survivor.getPictureData().values()).singleElement()
                  .satisfies(picture -> assertThat(picture.imageBytes()).containsExactly(1, 2, 3));
            softly.assertThat(mongoTemplate.findAll(Word.class)).extracting(Word::getId)
                  .containsExactlyInAnyOrderElementsOf(
                          kept.getVocabularyData().getWords().stream().map(Word::getId).toList());
            softly.assertThat(mongoTemplate.findAll(VocabularyData.class)).hasSize(1);
        });
    }

    @Test
    void deletingAnAdventure_deletesItsSavedGamesOnly(@Autowired MongoTemplate mongoTemplate) {
        AdventureData adventure = new AdventureData();
        TestSupporter.save(mongoTemplate, adventure);
        mongoTemplate.save(savedGame(adventure.getId(), 1));
        mongoTemplate.save(savedGame(adventure.getId(), 2));
        mongoTemplate.save(savedGame("another-adventure", 1));

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        assertThat(mongoTemplate.findAll(SavedGameData.class)).extracting(SavedGameData::getAdventureId)
                                                              .containsExactly("another-adventure");
    }

    // A delete that was cut off leaves an adventure with some of its parts gone. Spring Data cannot read a map of two or
    // more references when one target is missing, so these adventures no longer open - but they can be deleted again.
    @Test
    void anAdventureWithOneOfItsPicturesAndSoundsGone_canBeDeleted(@Autowired MongoTemplate mongoTemplate) {
        AdventureData adventure = new AdventureData();
        for (int i = 0; i < 2; i++) {
            PictureData picture = TestSupporter.pictureWith(new byte[] {1, 2, 3});
            adventure.getPictureData().put(picture.getId(), picture);
            SoundData sound = new SoundData();
            adventure.getSoundData().put(sound.getId(), sound);
        }
        TestSupporter.save(mongoTemplate, adventure);
        PictureData gonePicture = adventure.getPictureData().values().iterator().next();
        mongoTemplate.remove(gonePicture.getPictureContent());
        mongoTemplate.remove(gonePicture);
        mongoTemplate.remove(adventure.getSoundData().values().iterator().next());

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        assertNothingIsLeft(mongoTemplate);
    }

    @Test
    void aDeleteThatFailsPartWay_canBeRepeated(@Autowired MongoTemplate mongoTemplate) {
        AdventureData adventure = TestSupporter.createSampleAdventure("cut off");
        TestSupporter.save(mongoTemplate, adventure);
        SavedGameRepository failing = mock();
        doThrow(new IllegalStateException("connection lost")).when(failing).deleteByAdventureId(adventure.getId());
        AdventureService failingService = TestSupporter.adventureService(mongoTemplate, failing);

        assertThatThrownBy(() -> failingService.deleteAdventure(adventure.getId()))
                .isInstanceOf(IllegalStateException.class);

        assertThat(mongoTemplate.getCollection("adventures").countDocuments()).as("still there").isOne();
        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());
        assertNothingIsLeft(mongoTemplate);
    }

    @Test
    void anAdventureWithOneOfItsWordsGone_canBeDeleted(@Autowired MongoTemplate mongoTemplate) {
        AdventureData adventure = new AdventureData();
        Word lamp = adventure.getVocabularyData().createWord("lamp", Word.Type.NOUN);
        adventure.getVocabularyData().createWord("take", Word.Type.VERB);
        TestSupporter.save(mongoTemplate, adventure);
        mongoTemplate.remove(lamp);

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        assertNothingIsLeft(mongoTemplate);
    }

    @Test
    void anAdventureWithItsVocabularyGone_canBeDeleted(@Autowired MongoTemplate mongoTemplate) {
        AdventureData adventure = new AdventureData();
        TestSupporter.save(mongoTemplate, adventure);
        mongoTemplate.remove(adventure.getVocabularyData());

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(adventure.getId());

        assertNothingIsLeft(mongoTemplate);
    }

    @Test
    void anUnconvertedAdventureWithAMissingLocation_canBeDeleted(@Autowired MongoTemplate mongoTemplate) {
        mongoTemplate.getCollection("locations").insertOne(new Document("_id", "cellar"));
        mongoTemplate.getCollection("adventures").insertOne(
                new Document("_id", "old").append("title", "old form").append("locationData", new Document()
                        .append("cellar", new DBRef("locations", "cellar"))
                        .append("attic", new DBRef("locations", "attic"))));

        TestSupporter.adventureService(mongoTemplate).deleteAdventure("old");

        assertNothingIsLeft(mongoTemplate);
    }

    @Test
    void deletingAnUnknownAdventure_changesNothing(@Autowired MongoTemplate mongoTemplate) {
        AdventureData kept = TestSupporter.createSampleAdventure("kept");
        TestSupporter.save(mongoTemplate, kept);
        mongoTemplate.save(savedGame("missing", 1));

        TestSupporter.adventureService(mongoTemplate).deleteAdventure("missing");

        assertThat(mongoTemplate.findById(kept.getId(), AdventureData.class)).isNotNull();
        assertThat(mongoTemplate.findAll(SavedGameData.class)).hasSize(1);
    }

    private static void assertNothingIsLeft(MongoTemplate aMongoTemplate) {
        assertSoftly(softly -> {
            for (String collection : List.of("adventures", "vocabularies", "words", "pictures", "picturecontent",
                                             "sounds", "soundcontent")) {
                softly.assertThat(aMongoTemplate.getCollection(collection).countDocuments()).as(collection).isZero();
            }
        });
    }

    private static SavedGameData savedGame(String anAdventureId, int aSlot) {
        SavedGameData savedGame = new SavedGameData();
        savedGame.setId(SavedGameData.idFor("player", anAdventureId, aSlot));
        savedGame.setUserId("player");
        savedGame.setAdventureId(anAdventureId);
        savedGame.setSlot(aSlot);
        return savedGame;
    }
}
