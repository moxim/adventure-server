package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureSummary;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.StoredAdventures;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** What the lists of adventures read: computed by the database, without loading the adventures. */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class AdventureSummaryTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureService adventureService;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        adventureService = TestSupporter.adventureService(mongoTemplate);
    }

    @Test
    void carriesIdTitleNotesAndStartable() {
        AdventureData adventure = adventure("adv-1", "loc-1");
        adventure.setTitle("The Demo");
        adventure.setNotes("Ends at the bay.");
        adventureService.saveAdventureData(adventure);

        assertThat(adventureService.getAdventureSummaries())
                .containsExactly(new AdventureSummary("adv-1", "The Demo", "Ends at the bay.", true));
    }

    @Test
    void startableMatchesHasStartLocation() {
        adventureService.saveAdventureData(adventure("set", "loc-1"));
        adventureService.saveAdventureData(adventure("empty", ""));
        adventureService.saveAdventureData(adventure("unknown", "loc-9"));
        adventureService.saveAdventureData(adventure("without-start-field", "loc-1"));
        unset("without-start-field", "currentLocationId");
        adventureService.saveAdventureData(adventure("without-locations-field", "loc-1"));
        unset("without-locations-field", "locationData");

        List<AdventureSummary> summaries = adventureService.getAdventureSummaries();

        assertThat(summaries).filteredOn(AdventureSummary::startable).extracting(AdventureSummary::id)
                             .containsExactly("set");
        assertThat(summaries).hasSize(5);
        assertSoftly(softly -> summaries.forEach(summary ->
                softly.assertThat(summary.startable()).as(summary.id())
                      .isEqualTo(adventureService.findAdventureById(summary.id()).orElseThrow().hasStartLocation())));
    }

    @Test
    void missingTitleAndNotes_readAsEmptyTexts() {
        mongoTemplate.getCollection("adventures").insertOne(new Document("_id", "bare"));

        assertThat(adventureService.getAdventureSummaries())
                .containsExactly(new AdventureSummary("bare", "", "", false));
    }

    @Test
    void summariesOfSomeIds_giveOnlyThose() {
        adventureService.saveAdventureData(adventure("adv-1", "loc-1"));
        adventureService.saveAdventureData(adventure("adv-2", "loc-1"));
        adventureService.saveAdventureData(adventure("adv-3", ""));

        assertThat(adventureService.getAdventureSummaries(List.of("adv-1", "adv-3", "gone")))
                .extracting(AdventureSummary::id).containsExactlyInAnyOrder("adv-1", "adv-3");
    }

    @Test
    void anEmptyIdList_givesNone() {
        adventureService.saveAdventureData(adventure("adv-1", "loc-1"));

        assertThat(adventureService.getAdventureSummaries(List.of())).isEmpty();
    }

    @Test
    void summariesIncludeAnAdventureThatWasNotConverted() {
        StoredAdventures.insertFormatTwo(mongoTemplate);

        AdventureSummary summary = adventureService.getAdventureSummaries().getFirst();

        assertThat(summary.title()).isEqualTo("Nested");
        assertThat(summary.startable()).isTrue();
    }

    private void unset(String anId, String aField) {
        mongoTemplate.getCollection("adventures")
                     .updateOne(new Document("_id", anId), new Document("$unset", new Document(aField, "")));
    }

    /** An adventure with the one location "loc-1". */
    private static AdventureData adventure(String anId, String aStartLocationId) {
        AdventureData adventure = new AdventureData();
        adventure.setId(anId);
        LocationData location = new LocationData();
        location.setId("loc-1");
        adventure.getLocationData().put(location.getId(), location);
        adventure.setCurrentLocationId(aStartLocationId);
        return adventure;
    }
}
