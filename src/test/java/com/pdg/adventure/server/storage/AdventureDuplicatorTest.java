package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.SoundContentData;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureDuplicator;
import com.pdg.adventure.server.storage.service.EmbeddedKeys;
import com.pdg.adventure.server.testhelper.TestSupporter;

/**
 * Duplicating an adventure must produce a fully independent copy: every document that belongs to
 * the original (locations, containers, items, pictures, vocabulary, words) is copied under a new
 * id, and every reference inside the copy points at the copy's own documents. The decisive check
 * is that deleting the copy leaves the original untouched.
 */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class AdventureDuplicatorTest {

    private static final List<String> COLLECTIONS =
            List.of("adventures", "pictures", "picturecontent", "sounds", "soundcontent", "vocabularies", "words");

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureData original;
    private LocationData cellar;
    private LocationData attic;
    private ItemData lamp;
    private ItemData key;
    private PictureData picture;
    private SoundData sound;
    private Word takeWord;
    private Word grabWord;

    @BeforeEach
    void saveOriginalAdventure() {
        mongoTemplate.getDb().drop();

        original = new AdventureData();
        original.setTitle("Original");
        original.setFont(AdventureFont.MEDIEVAL_SHARP);

        takeWord = original.getVocabularyData().createWord("take", Word.Type.VERB);
        grabWord = original.getVocabularyData().createSynonym("grab", takeWord);

        cellar = new LocationData();
        attic = new LocationData();
        lamp = new ItemData();
        lamp.setAdventureId(original.getId());
        lamp.setLocationId(cellar.getId());
        lamp.setParentContainerId(cellar.getItemContainerData().getId());
        cellar.getItemContainerData().getItems().add(lamp);

        DirectionData up = new DirectionData();
        up.setDestinationId(attic.getId());
        cellar.getDirectionsData().add(up);

        picture = new PictureData();
        picture.setAdventureId(original.getId());
        picture.setName("cellar.png");
        picture.setPictureContent(TestSupporter.pictureContent("picture-content-1", new byte[] {1, 2, 3}));
        picture.setContentType("image/png");
        cellar.setPictureId(picture.getId());
        original.getPictureData().put(picture.getId(), picture);

        SoundContentData soundContent = new SoundContentData();
        soundContent.setId("sound-content-1");
        soundContent.setContent(new byte[] {4, 5, 6});
        sound = new SoundData();
        sound.setAdventureId(original.getId());
        sound.setName("creaking_door");
        sound.setContent(soundContent);
        original.getSoundData().put(sound.getId(), sound);

        original.getLocationData().put(cellar.getId(), cellar);
        original.getLocationData().put(attic.getId(), attic);
        original.setCurrentLocationId(cellar.getId());

        key = new ItemData();
        key.setAdventureId(original.getId());
        original.getPlayerPocket().getItems().add(key);

        MessageData message = new MessageData("greeting", "hello");
        original.getMessages().put(message.getId(), message);

        TestSupporter.save(mongoTemplate, original);
    }

    private AdventureDuplicator duplicator() {
        return new AdventureDuplicator(mongoTemplate);
    }

    private Set<String> allIds(String collection) {
        Set<String> ids = new HashSet<>();
        mongoTemplate.getCollection(collection).find().forEach(doc -> ids.add(doc.get("_id").toString()));
        return ids;
    }

    @Test
    void duplicateStartsFromAPersistedOriginal() {
        // guards the fixture: the vocabulary must really be stored, or the copy checks prove nothing
        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.getCollection("adventures").countDocuments()).isEqualTo(1);
            // 2 locations, 4 containers (with the pocket and the items that are not placed) and 2 items
            softly.assertThat(EmbeddedKeys.of(mongoTemplate, original.getId())).hasSize(8);
            softly.assertThat(mongoTemplate.getCollectionNames()).doesNotContain("locations", "containers", "items");
            softly.assertThat(mongoTemplate.getCollection("pictures").countDocuments()).isEqualTo(1);
            softly.assertThat(mongoTemplate.getCollection("sounds").countDocuments()).isEqualTo(1);
            softly.assertThat(mongoTemplate.getCollection("soundcontent").countDocuments()).isEqualTo(1);
            softly.assertThat(mongoTemplate.getCollection("vocabularies").countDocuments()).isEqualTo(1);
            softly.assertThat(mongoTemplate.getCollection("words").countDocuments()).isEqualTo(2);
        });
    }

    @Test
    void duplicateDoublesEveryCollectionAndSharesNoDocumentId() {
        Set<String> idsBefore = new HashSet<>();
        COLLECTIONS.forEach(c -> idsBefore.addAll(allIds(c)));
        long[] countsBefore = COLLECTIONS.stream()
                                         .mapToLong(c -> mongoTemplate.getCollection(c).countDocuments()).toArray();

        String copyId = duplicator().duplicate(original.getId(), "Copy of Original");

        assertThat(copyId).isNotEqualTo(original.getId());
        assertSoftly(softly -> {
            for (int i = 0; i < COLLECTIONS.size(); i++) {
                softly.assertThat(mongoTemplate.getCollection(COLLECTIONS.get(i)).countDocuments())
                      .as(COLLECTIONS.get(i)).isEqualTo(countsBefore[i] * 2);
            }
            Set<String> newIds = new HashSet<>();
            COLLECTIONS.forEach(c -> newIds.addAll(allIds(c)));
            newIds.removeAll(idsBefore);
            softly.assertThat(newIds).as("new ids").hasSize(idsBefore.size());
            softly.assertThat(EmbeddedKeys.of(mongoTemplate, copyId)).hasSize(8)
                  .doesNotContainAnyElementsOf(EmbeddedKeys.of(mongoTemplate, original.getId()));
        });
    }

    @Test
    void duplicateReferencesPointAtTheCopysOwnDocuments() {
        String copyId = duplicator().duplicate(original.getId(), "Copy of Original");

        AdventureData copy = mongoTemplate.findById(copyId, AdventureData.class);
        assertThat(copy).isNotNull();

        Set<String> originalLocationIds = Set.of(cellar.getId(), attic.getId());
        LocationData copiedCellar = copy.getLocationData().values().stream()
                                        .filter(l -> !l.getDirectionsData().isEmpty()).findFirst().orElseThrow();
        assertSoftly(softly -> {
            softly.assertThat(copy.getTitle()).isEqualTo("Copy of Original");
            softly.assertThat(copy.getFont()).as("run font").isEqualTo(AdventureFont.MEDIEVAL_SHARP);
            softly.assertThat(copy.getLocationData()).hasSize(2);
            softly.assertThat(copy.getLocationData().keySet()).doesNotContainAnyElementsOf(originalLocationIds);
            copy.getLocationData().forEach((key, location) ->
                    softly.assertThat(location.getId()).as("map key matches location id").isEqualTo(key));
            softly.assertThat(copy.getLocationData()).as("current location")
                  .containsKey(copy.getCurrentLocationId());
            softly.assertThat(copy.getLocationData())
                  .as("direction destination")
                  .containsKey(copiedCellar.getDirectionsData().iterator().next().getDestinationId());
            softly.assertThat(copy.getPictureData()).as("picture of location")
                  .containsKey(copiedCellar.getPictureId());
            softly.assertThat(copy.getPictureData().get(copiedCellar.getPictureId()).getAdventureId())
                  .as("picture adventureId").isEqualTo(copyId);
            softly.assertThat(copy.getPictureData().get(copiedCellar.getPictureId()).imageBytes())
                  .as("picture content").containsExactly(1, 2, 3);

            ItemData copiedLamp = copiedCellar.getItemContainerData().getItems().getFirst();
            softly.assertThat(copiedLamp.getId()).isNotEqualTo(lamp.getId());
            softly.assertThat(copiedLamp.getAdventureId()).as("item adventureId").isEqualTo(copyId);
            softly.assertThat(copiedLamp.getLocationId()).as("item locationId").isEqualTo(copiedCellar.getId());
            softly.assertThat(copiedLamp.getParentContainerId()).as("item parent container")
                  .isEqualTo(copiedCellar.getItemContainerData().getId());
            softly.assertThat(copy.getPlayerPocket().getItems()).as("pocket items").hasSize(1);
            softly.assertThat(copy.getPlayerPocket().getItems().getFirst().getId()).isNotEqualTo(key.getId());
            softly.assertThat(copy.getMessages()).as("embedded messages").hasSize(1);

            VocabularyData vocabulary = copy.getVocabularyData();
            softly.assertThat(vocabulary).as("vocabulary").isNotNull();
            softly.assertThat(vocabulary.getWords()).extracting(Word::getText)
                  .containsExactlyInAnyOrder("take", "grab");
            softly.assertThat(vocabulary.getWords()).extracting(Word::getId)
                  .doesNotContain(takeWord.getId(), grabWord.getId());
            softly.assertThat(vocabulary.findWord("grab").orElseThrow().getSynonym())
                  .as("synonym").isEqualTo(vocabulary.findWord("take").orElseThrow());
        });
    }

    @Test
    void deletingTheCopyLeavesTheOriginalIntact() {
        String copyId = duplicator().duplicate(original.getId(), "Copy of Original");

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(copyId);

        AdventureData survivor = mongoTemplate.findById(original.getId(), AdventureData.class);
        assertSoftly(softly -> {
            softly.assertThat(survivor).isNotNull();
            softly.assertThat(survivor.getTitle()).isEqualTo("Original");
            softly.assertThat(survivor.getLocationData()).hasSize(2);
            softly.assertThat(survivor.getLocationData().get(cellar.getId()).getItemContainerData().getItems())
                  .extracting(ItemData::getId).containsExactly(lamp.getId());
            softly.assertThat(survivor.getPlayerPocket().getItems()).extracting(ItemData::getId)
                  .containsExactly(key.getId());
            softly.assertThat(survivor.getVocabularyData().getWords()).hasSize(2);
            softly.assertThat(mongoTemplate.getCollection("adventures").countDocuments()).isEqualTo(1);
            softly.assertThat(EmbeddedKeys.ofAll(mongoTemplate)).hasSize(8);
            softly.assertThat(mongoTemplate.getCollection("words").countDocuments()).isEqualTo(2);
        });
    }

    @Test
    void duplicateLeavesTheOriginalDocumentsUnchanged() {
        Document before = mongoTemplate.getCollection("adventures")
                                       .find(new Document("_id", original.getId())).first();

        duplicator().duplicate(original.getId(), "Copy of Original");

        Document after = mongoTemplate.getCollection("adventures")
                                      .find(new Document("_id", original.getId())).first();
        assertThat(after).isEqualTo(before);
    }

    @Test
    void duplicatingAnUnknownAdventureFails() {
        assertThatThrownBy(() -> duplicator().duplicate("does-not-exist", "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does-not-exist");
    }

    @Test
    void duplicateCopiesAHolderAndWhatItHolds() {
        ItemContainerData cat = new ItemContainerData("cat");
        ItemData coin = new ItemData();
        cat.getItems().add(coin);
        cellar.getItemContainerData().getItems().add(cat);
        TestSupporter.save(mongoTemplate, original);

        String copyId = duplicator().duplicate(original.getId(), "Copy of Original");
        AdventureData copy = mongoTemplate.findById(copyId, AdventureData.class);

        ItemContainerData copiedCat = copy.getLocationData().values().stream()
                                          .flatMap(location -> location.getItemContainerData().getItems().stream())
                                          .filter(ItemContainerData.class::isInstance)
                                          .map(ItemContainerData.class::cast)
                                          .findFirst().orElseThrow();
        assertThat(copiedCat.getId()).isNotEqualTo(cat.getId());
        assertThat(copiedCat.getItems()).singleElement()
                                        .satisfies(item -> assertThat(item.getId()).isNotEqualTo(coin.getId()));

        TestSupporter.adventureService(mongoTemplate).deleteAdventure(copyId);

        assertThat(EmbeddedKeys.ofAll(mongoTemplate)).hasSize(10)
                                                     .contains("items/" + coin.getId(), "containers/" + cat.getId());
    }

    @Test
    void duplicate_renewsTheIdsOfUnplacedItems() {
        ItemData ghost = new ItemData();
        TestSupporter.addUnplaced(original, ghost);
        CreateActionData create = new CreateActionData();
        create.setThingId(ghost.getId());
        create.setContainerId(cellar.getItemContainerData().getId());
        CommandData ringBell = new CommandData();
        ringBell.getActions().add(create);
        cellar.setCommandProviderData(TestSupporter.createCommandProvider("ring", ringBell));
        TestSupporter.save(mongoTemplate, original);

        AdventureData copy = mongoTemplate.findById(duplicator().duplicate(original.getId(), "Copy of Original"),
                                                    AdventureData.class);

        ItemData copiedGhost = copy.getUnplacedItems().getItems().getFirst();
        assertThat(copiedGhost.getId()).isNotEqualTo(ghost.getId());
        assertThat(copy.getUnplacedItems().getId()).isNotEqualTo(original.getUnplacedItems().getId());
        assertThat(copiedGhost.getParentContainerId()).isEqualTo(copy.getUnplacedItems().getId());
        LocationData copiedCellar = copy.getLocationData().get(copy.getCurrentLocationId());
        assertThat(copiedCellar.getCommandProviderData().getAvailableCommands().get("ring").getCommands().getFirst()
                               .getActions().getFirst())
                .isInstanceOfSatisfying(CreateActionData.class, action -> {
                    assertThat(action.getThingId()).isEqualTo(copiedGhost.getId());
                    assertThat(action.getContainerId()).isEqualTo(copiedCellar.getItemContainerData().getId());
                });
    }

    @Test
    void duplicate_renewsThePlaceOfADoAllAction() {
        ItemContainerData chest = new ItemContainerData("chest");
        cellar.getItemContainerData().getItems().add(chest);
        DoAllActionData doAll = new DoAllActionData();
        doAll.setScope(DoAllScope.INSIDE);
        doAll.setContainerId(chest.getId());
        CommandData emptyAll = new CommandData();
        emptyAll.getActions().add(doAll);
        cellar.setCommandProviderData(TestSupporter.createCommandProvider("empty", emptyAll));
        TestSupporter.save(mongoTemplate, original);

        AdventureData copy = mongoTemplate.findById(duplicator().duplicate(original.getId(), "Copy of Original"),
                                                    AdventureData.class);

        LocationData copiedCellar = copy.getLocationData().get(copy.getCurrentLocationId());
        String copiedChestId = copiedCellar.getItemContainerData().getItems().stream()
                                           .filter(ItemContainerData.class::isInstance)
                                           .reduce((_, last) -> last).orElseThrow().getId();
        assertThat(copiedChestId).isNotEqualTo(chest.getId());
        assertThat(copiedCellar.getCommandProviderData().getAvailableCommands().get("empty").getCommands().getFirst()
                               .getActions().getFirst())
                .isInstanceOfSatisfying(DoAllActionData.class, action -> {
                    assertThat(action.getScope()).isEqualTo(DoAllScope.INSIDE);
                    assertThat(action.getContainerId()).isEqualTo(copiedChestId);
                });
    }

    @Test
    void duplicate_renewsThePlaceOfAnAutoTake2Action() {
        ItemContainerData chest = new ItemContainerData("chest");
        cellar.getItemContainerData().getItems().add(chest);
        AutoTake2ActionData takeOut = new AutoTake2ActionData();
        takeOut.setContainerId(chest.getId());
        CommandData takeAny = new CommandData();
        takeAny.getActions().add(takeOut);
        cellar.setCommandProviderData(TestSupporter.createCommandProvider("take", takeAny));
        TestSupporter.save(mongoTemplate, original);

        AdventureData copy = mongoTemplate.findById(duplicator().duplicate(original.getId(), "Copy of Original"),
                                                    AdventureData.class);

        LocationData copiedCellar = copy.getLocationData().get(copy.getCurrentLocationId());
        String copiedChestId = copiedCellar.getItemContainerData().getItems().stream()
                                           .filter(ItemContainerData.class::isInstance)
                                           .reduce((_, last) -> last).orElseThrow().getId();
        assertThat(copiedChestId).isNotEqualTo(chest.getId());
        assertThat(copiedCellar.getCommandProviderData().getAvailableCommands().get("take").getCommands().getFirst()
                               .getActions().getFirst())
                .isInstanceOfSatisfying(AutoTake2ActionData.class,
                                        action -> assertThat(action.getContainerId()).isEqualTo(copiedChestId));
    }
}
