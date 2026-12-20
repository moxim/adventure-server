package com.pdg.adventure.server.storage.service;

import com.mongodb.DBRef;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.testhelper.StoredAdventures;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.support.ExpectedLogErrors;

/** Moving the locations, containers and items of earlier builders into their adventures at startup. */
@DataMongoTest
@Import({MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
         de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class OwnedDocumentsMigrationTest {
    private static final String NESTED = "adventure-nested";

    @Autowired
    private MongoTemplate mongoTemplate;

    private OwnedDocumentsMigration migration;
    private AdventureService adventureService;

    @BeforeEach
    void storeTheRecordedAdventure() {
        mongoTemplate.getDb().drop();
        StoredAdventures.insertFormatTwo(mongoTemplate);
        migration = new OwnedDocumentsMigration(mongoTemplate);
        adventureService = TestSupporter.adventureService(mongoTemplate);
    }

    @Test
    void movesEverythingIntoTheAdventure() {
        assertThat(migration.migrate()).isEqualTo(1);

        AdventureData adventure = load(NESTED);
        assertThat(adventure.getCurrentLocationId()).isEqualTo("loc-cellar");
        assertThat(adventure.getLocationData()).containsOnlyKeys("loc-cellar", "loc-attic");
        adventure.getLocationData().forEach((key, location) -> assertThat(location.getId()).isEqualTo(key));

        LocationData cellar = adventure.getLocationData().get("loc-cellar");
        assertNoun(cellar.getDescriptionData().getNoun(), "cellar");
        assertThat(cellar.getPictureId()).isEqualTo("picture-cellar");
        assertThat(cellar.getItemContainerData().getId()).isEqualTo("box-cellar");
        assertThat(ids(cellar.getItemContainerData())).containsExactly("item-lamp", "item-chest");
        assertNoun(cellar.getItemContainerData().getItems().getFirst().getDescriptionData().getNoun(), "lamp");
        ItemContainerData chest = (ItemContainerData) cellar.getItemContainerData().getItems().get(1);
        assertThat(chest.getMaxWeight()).isEqualTo(40);
        assertThat(chest.getOrdersData().countCommands()).isEqualTo(1);
        ItemContainerData bag = (ItemContainerData) chest.getItems().getFirst();
        assertThat(bag.getId()).isEqualTo("item-bag");
        assertThat(bag.getMaxSize()).isEqualTo(3);
        ItemData coin = bag.getItems().getFirst();
        assertThat(coin.getClass()).isEqualTo(ItemData.class);
        assertThat(coin.getId()).isEqualTo("item-coin");
        assertThat(coin.getParentContainerId()).isEqualTo("item-bag");
        assertThat(coin.getWeight()).isEqualTo(2);
        assertNoun(coin.getDescriptionData().getNoun(), "coin");

        DirectionData exit = cellar.getDirectionsData().iterator().next();
        assertThat(exit.getDestinationId()).isEqualTo("loc-attic");
        CommandData take = cellar.getCommandProviderData().getAvailableCommands().get("chain-take").getCommands()
                                 .getFirst();
        assertNoun(take.getCommandDescription().getVerb(), "take");
        assertThat(take.getActions().getFirst()).isInstanceOfSatisfying(MoveItemActionData.class, move -> {
            assertThat(move.getThingId()).isEqualTo("item-coin");
            assertThat(move.getDestinationId()).isEqualTo("box-pocket");
        });

        LocationData attic = adventure.getLocationData().get("loc-attic");
        assertThat(attic.getItemContainerData().getId()).isEqualTo("box-attic");
        assertThat(attic.getItemContainerData().getItems()).isEmpty();
        assertThat(adventure.getPlayerPocket().getId()).isEqualTo("box-pocket");
        assertThat(ids(adventure.getPlayerPocket())).containsExactly("item-key");

        assertThat(mongoTemplate.getCollectionNames()).contains("adventures", "words")
                                                      .doesNotContain("locations", "containers", "items");
    }

    @Test
    void runningAgainChangesNothing() {
        migration.migrate();
        Document converted = adventureDocument(NESTED);

        assertThat(migration.migrate()).isZero();

        assertThat(adventureDocument(NESTED)).isEqualTo(converted);
    }

    @Test
    void aMigrationThatWasCutOff_finishesOnTheNextRun() {
        migration.migrate();
        Document converted = adventureDocument(NESTED);
        Map<String, List<Document>> old = StoredAdventures.formatTwoDocuments();
        OwnedDocuments.COLLECTIONS.forEach(name -> mongoTemplate.getCollection(name).insertMany(old.get(name)));
        mongoTemplate.getCollection("items").insertOne(new Document("_id", "item-stray"));

        assertThat(migration.migrate()).isZero();

        assertThat(adventureDocument(NESTED)).isEqualTo(converted);
        assertThat(storedIds("items")).containsExactly("item-stray");
        assertThat(mongoTemplate.getCollectionNames()).doesNotContain("locations", "containers");
    }

    @Test
    @ExpectedLogErrors(from = OwnedDocumentsMigration.class,
                       value = "Could not move the locations, containers and items of adventure adventure-nested")
    void aDanglingReference_leavesThatAdventureUntouchedAndConvertsTheOthers() {
        String otherId = insertAnotherAdventure();
        mongoTemplate.getCollection("items").deleteOne(new Document("_id", "item-coin"));
        Document damaged = adventureDocument(NESTED);

        assertThat(migration.migrate()).isEqualTo(1);

        assertThat(adventureDocument(NESTED)).isEqualTo(damaged);
        assertThat(storedIds("locations")).containsExactlyInAnyOrder("loc-cellar", "loc-attic");
        assertThat(storedIds("containers")).containsExactlyInAnyOrder("box-cellar", "box-attic", "box-pocket",
                                                                      "item-chest", "item-bag");
        assertThat(storedIds("items")).containsExactlyInAnyOrder("item-lamp", "item-key");
        assertThat(OwnedDocuments.embeddedIn(adventureDocument(otherId))).hasSize(10);
        assertThat(load(otherId).getLocationData()).hasSize(2);

        // it still opens, and its next save converts it, without the entry that led nowhere
        AdventureData opened = load(NESTED);
        adventureService.saveAdventureData(opened);
        assertThat(OwnedDocuments.hasReferences(adventureDocument(NESTED))).isFalse();
        // the save adds the list of items that are not placed
        assertThat(EmbeddedKeys.of(adventureDocument(NESTED))).hasSize(10).doesNotContain("items/item-coin");
        migration.migrate();
        assertThat(mongoTemplate.getCollectionNames()).doesNotContain("locations", "containers", "items");
    }

    @Test
    @ExpectedLogErrors(from = OwnedDocumentsMigration.class,
                       value = "Could not move the locations, containers and items of adventure adventure-nested")
    void anAdventureWithAnItemReferencedTwice_staysAsItIsAndStillOpens() {
        mongoTemplate.getCollection("containers").updateOne(new Document("_id", "box-pocket"),
                                                            Updates.push("items", new DBRef("items", "item-coin")));
        Document before = adventureDocument(NESTED);

        assertThat(migration.migrate()).isZero();

        assertThat(adventureDocument(NESTED)).isEqualTo(before);
        assertThat(storedIds("items")).hasSize(3);
        AdventureData opened = load(NESTED);
        assertThat(ids(opened.getPlayerPocket())).containsExactly("item-key", "item-coin");
        assertThat(opened.getLocationData().get("loc-cellar").getItemContainerData().getItems()).hasSize(2);

        adventureService.saveAdventureData(opened);
        assertThat(EmbeddedKeys.of(adventureDocument(NESTED))).hasSize(12)
                                                             .filteredOn("items/item-coin"::equals).hasSize(2);
    }

    @Test
    void anUnreachableDocument_isLeftInItsCollection() {
        mongoTemplate.getCollection("containers").insertOne(new Document("_id", "box-stray"));
        mongoTemplate.getCollection("containers").insertOne(new Document("_id", "item-lamp")); // an item's id, not its form

        migration.migrate();

        assertThat(storedIds("containers")).containsExactlyInAnyOrder("box-stray", "item-lamp");
        assertThat(mongoTemplate.getCollectionNames()).doesNotContain("locations", "items");
    }

    private String insertAnotherAdventure() {
        Map<String, List<Document>> copies = AdventureDocumentGraph.copyWithNewIds(
                new LinkedHashMap<>(StoredAdventures.formatTwoDocuments()));
        new AdventureDocumentGraph(mongoTemplate).insertAll(copies);
        return copies.get("adventures").getFirst().getString("_id");
    }

    private AdventureData load(String anId) {
        return adventureService.findAdventureById(anId).orElseThrow();
    }

    private Document adventureDocument(String anId) {
        return mongoTemplate.getCollection("adventures").find(new Document("_id", anId)).first();
    }

    private List<String> storedIds(String aCollection) {
        List<String> result = new ArrayList<>();
        mongoTemplate.getCollection(aCollection).find().forEach(document -> result.add(document.getString("_id")));
        return result;
    }

    private static List<String> ids(ItemContainerData aContainer) {
        return aContainer.getItems().stream().filter(Objects::nonNull).map(ItemData::getId).toList();
    }

    private static void assertNoun(Word aWord, String aText) {
        assertSoftly(softly -> {
            softly.assertThat(aWord.getId()).isEqualTo("word-" + aText);
            softly.assertThat(aWord.getText()).isEqualTo(aText);
        });
    }
}
