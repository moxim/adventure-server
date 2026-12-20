package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** Items that are nowhere at the start are stored in a list of the adventure; adventures from before it have none. */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class UnplacedItemsStorageTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureService adventureService;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        adventureService = TestSupporter.adventureService(mongoTemplate);
        adventure = new AdventureData();
    }

    @Test
    void savedAndLoaded_keepsTheItemsAndWhatTheyHold() {
        ItemData ghost = new ItemData();
        ItemContainerData chest = new ItemContainerData("chest");
        ItemData coin = new ItemData();
        chest.getItems().add(coin);
        TestSupporter.addUnplaced(adventure, ghost);
        TestSupporter.addUnplaced(adventure, chest);
        adventureService.saveAdventureData(adventure);

        ItemContainerData loaded = loaded().getUnplacedItems();

        assertThat(loaded.getId()).isEqualTo(adventure.getUnplacedItems().getId());
        assertThat(loaded.getItems()).extracting(ItemData::getId).containsExactly(ghost.getId(), chest.getId());
        assertThat(loaded.getItems()).extracting(ItemData::getParentContainerId).containsOnly(loaded.getId());
        assertThat(loaded.getItems().get(1)).isInstanceOfSatisfying(
                ItemContainerData.class,
                holder -> assertThat(holder.getItems()).extracting(ItemData::getId).containsExactly(coin.getId()));
    }

    @Test
    void anAdventureStoredWithoutTheField_hasNone() {
        TestSupporter.addUnplaced(adventure, new ItemData());
        adventureService.saveAdventureData(adventure);
        mongoTemplate.getCollection("adventures").updateOne(new Document("_id", adventure.getId()),
                                                            new Document("$unset", new Document("unplacedItems", "")));

        assertThat(loaded().getUnplacedItems().getItems()).isEmpty();
    }

    private AdventureData loaded() {
        return adventureService.findAdventureById(adventure.getId()).orElseThrow();
    }
}
