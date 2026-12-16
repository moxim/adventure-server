package com.pdg.adventure.server.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.convert.LazyLoadingProxy;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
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
import com.pdg.adventure.model.basic.BasicData;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/**
 * Deleting an adventure must remove every document that belongs to it: locations, their
 * containers and items, and the player's pocket. Messages and system messages are embedded
 * directly in the adventure document (not {@code @DBRef}), so they round-trip and disappear
 * along with it automatically - this test also proves that round-trip actually works.
 * <p>
 * The service reloads the adventure before it deletes it, so the content of pictures and sounds and the player pocket
 * are lazy-loading proxies, just as in production.
 */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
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

        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.findAll(ItemContainerData.class))
                  .as("containers after save (location container + pocket)").hasSize(2);
            softly.assertThat(mongoTemplate.findAll(ItemData.class))
                  .as("items after save").hasSize(2);
        });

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
            softly.assertThat(mongoTemplate.findAll(LocationData.class))
                  .as("locations").isEmpty();
            softly.assertThat(mongoTemplate.findAll(ItemContainerData.class))
                  .as("containers").isEmpty();
            softly.assertThat(mongoTemplate.findAll(ItemData.class))
                  .as("items").isEmpty();
        });
    }

    @Test
    void deletingALocationRemovesItsContainerAndItems(@Autowired MongoTemplate mongoTemplate) {
        // given: an adventure with two locations, each holding one item
        AdventureData adventure = new AdventureData();
        adventure.setTitle("location delete test");

        LocationData keptLocation = new LocationData();
        ItemData keptItem = new ItemData();
        keptLocation.getItemContainerData().getItems().add(keptItem);
        adventure.getLocationData().put(keptLocation.getId(), keptLocation);

        LocationData doomedLocation = new LocationData();
        ItemData doomedItem = new ItemData();
        doomedLocation.getItemContainerData().getItems().add(doomedItem);
        adventure.getLocationData().put(doomedLocation.getId(), doomedLocation);

        TestSupporter.save(mongoTemplate, adventure);
        assertThat(mongoTemplate.findAll(ItemContainerData.class))
                .as("containers after save (pocket + 2 location containers)").hasSize(3);

        // when: deleting one location the way LocationsMenuView does — remove it from the
        // adventure's map, delete the location, save the adventure
        AdventureService adventureService = TestSupporter.adventureService(mongoTemplate);
        adventure.getLocationData().remove(doomedLocation.getId());
        adventureService.deleteLocation(doomedLocation.getId());
        adventureService.saveAdventureData(adventure);

        // then: the deleted location's container and item are gone, everything else survives
        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.findAll(LocationData.class)).extracting(BasicData::getId)
                  .as("locations").containsExactly(keptLocation.getId());
            softly.assertThat(mongoTemplate.findAll(ItemContainerData.class)).extracting(BasicData::getId)
                  .as("only the kept location's container and the pocket may remain")
                  .containsExactlyInAnyOrder(keptLocation.getItemContainerData().getId(),
                                             adventure.getPlayerPocket().getId());
            softly.assertThat(mongoTemplate.findAll(ItemData.class)).extracting(BasicData::getId)
                  .as("items").containsExactly(keptItem.getId());
        });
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

    private static SavedGameData savedGame(String anAdventureId, int aSlot) {
        SavedGameData savedGame = new SavedGameData();
        savedGame.setId(SavedGameData.idFor("player", anAdventureId, aSlot));
        savedGame.setUserId("player");
        savedGame.setAdventureId(anAdventureId);
        savedGame.setSlot(aSlot);
        return savedGame;
    }
}
