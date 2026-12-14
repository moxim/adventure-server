package com.pdg.adventure.server.storage.service;

import com.mongodb.DBRef;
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

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.model.action.PictureActionData;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;

/** Giving Overlay actions stored before they covered an area (cell and picture only) a width and a height of 1. */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class OverlayActionSizeMigrationTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private OverlayActionSizeMigration migration;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        migration = new OverlayActionSizeMigration(mongoTemplate);
    }

    private static Document overlay(String anId) {
        return new Document("_id", anId).append("_class", OverlayActionData.class.getName())
                                        .append("x", 3).append("y", 4).append("pictureId", "p");
    }

    private static Document sized(String anId, int aWidth, int aHeight) {
        return overlay(anId).append("width", aWidth).append("height", aHeight);
    }

    /** A document that nests the actions two lists deep, next to a reference that must survive. */
    private static Document holder(String anId, Document... someActions) {
        return new Document("_id", anId)
                .append("pictureRef", new DBRef("pictures", "p")) // read back as a DBRef, not as a Document
                .append("workflow", new Document("commands",
                                                 List.of(new Document("actions", List.of(someActions)))));
    }

    private void insert(String aCollection, Document aDocument) {
        mongoTemplate.getCollection(aCollection).insertOne(aDocument);
    }

    private Document stored(String aCollection, String anId) {
        return mongoTemplate.getCollection(aCollection).find(new Document("_id", anId)).first();
    }

    @Test
    void migrate_addsASizeOfOne_inEveryCollectionThatHoldsCommands() {
        List<String> collections = List.of("adventures", "locations", "items", "containers");
        collections.forEach(name -> insert(name, holder(name, overlay("a-" + name))));

        int migrated = migration.migrate();

        assertSoftly(softly -> {
            softly.assertThat(migrated).isEqualTo(4);
            collections.forEach(name -> softly.assertThat(stored(name, name)).as(name)
                                              .isEqualTo(holder(name, sized("a-" + name, 1, 1))));
        });
    }

    @Test
    void migrate_keepsAStoredSize() {
        insert("locations", holder("l", overlay("a").append("width", 3), sized("b", 4, 2)));

        int migrated = migration.migrate();

        assertSoftly(softly -> {
            softly.assertThat(migrated).isEqualTo(1);
            softly.assertThat(stored("locations", "l"))
                  .isEqualTo(holder("l", sized("a", 3, 1), sized("b", 4, 2)));
        });
    }

    @Test
    void migrate_isRepeatable() {
        insert("locations", holder("l", overlay("a"), overlay("b")));
        assertThat(migration.migrate()).isEqualTo(2);

        assertThat(migration.migrate()).isZero();
    }

    @Test
    void migrate_leavesOtherActionsAlone() {
        Document picture = new Document("_id", "a").append("_class", PictureActionData.class.getName())
                                                   .append("pictureId", "p");
        insert("items", holder("i", picture));

        int migrated = migration.migrate();

        assertSoftly(softly -> {
            softly.assertThat(migrated).isZero();
            softly.assertThat(stored("items", "i")).isEqualTo(holder("i", picture));
        });
    }

    @Test
    void overlayMigrationRecognisesTheAlias() {
        Document aliased = new Document("_id", "a").append("_class", "action.Overlay")
                                                   .append("x", 3).append("y", 4).append("pictureId", "p");
        insert("items", holder("i", aliased));

        int migrated = migration.migrate();

        Document action = stored("items", "i").get("workflow", Document.class)
                                              .getList("commands", Document.class).getFirst()
                                              .getList("actions", Document.class).getFirst();
        assertSoftly(softly -> {
            softly.assertThat(migrated).isEqualTo(1);
            softly.assertThat(action).containsEntry("width", 1).containsEntry("height", 1);
        });
    }

    /** An export file written before the change can be imported after the migration has run. */
    @Test
    void anOverlayStoredWithoutSize_readsAsOneByOne() {
        OverlayActionData read = mongoTemplate.getConverter().read(OverlayActionData.class, overlay("a"));

        assertThat(read).extracting(OverlayActionData::getX, OverlayActionData::getWidth, OverlayActionData::getHeight)
                        .containsExactly(3, 1, 1);
    }
}
