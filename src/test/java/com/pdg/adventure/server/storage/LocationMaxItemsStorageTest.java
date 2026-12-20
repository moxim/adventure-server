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
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** How many things a location holds is stored with it; locations stored before that was possible hold 99. */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class LocationMaxItemsStorageTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureService adventureService;
    private AdventureData adventure;
    private LocationData hall;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        adventureService = TestSupporter.adventureService(mongoTemplate);
        adventure = new AdventureData();
        hall = new LocationData();
        adventure.getLocationData().put(hall.getId(), hall);
    }

    @Test
    void aLocationStoredWithoutALimit_holds99() {
        hall.setMaxItems(10);
        adventureService.saveAdventureData(adventure);
        var result = mongoTemplate.getCollection("adventures").updateOne(
                new Document("_id", adventure.getId()),
                new Document("$unset", new Document("locationData." + hall.getId() + ".maxItems", "")));
        assertThat(result.getModifiedCount()).as("the limit was stored").isEqualTo(1);

        assertThat(reloadedHall().getMaxItems()).isEqualTo(99);
    }

    @Test
    void aChosenLimit_isKept() {
        hall.setMaxItems(10);
        adventureService.saveAdventureData(adventure);

        assertThat(reloadedHall().getMaxItems()).isEqualTo(10);
    }

    private LocationData reloadedHall() {
        return adventureService.findAdventureById(adventure.getId()).orElseThrow().getLocationData().get(hall.getId());
    }
}
