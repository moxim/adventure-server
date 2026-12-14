package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;

/** Moving the image bytes of pictures stored before the split (inline in the picture document) to their own documents. */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class PictureContentMigrationTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private PictureContentMigration migration;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        migration = new PictureContentMigration(mongoTemplate);
    }

    private void insertLegacyPicture(String anId, byte[] aContent) {
        mongoTemplate.getCollection("pictures").insertOne(
                new Document("_id", anId).append("name", anId).append("contentType", "image/png")
                                         .append("content", new Binary(aContent))
                                         .append("_class", PictureData.class.getName()));
    }

    @Test
    void migrate_movesInlineBytesToContentDocuments() {
        insertLegacyPicture("a", new byte[] {1, 2});
        insertLegacyPicture("b", new byte[] {3});

        int migrated = migration.migrate();

        assertSoftly(softly -> {
            softly.assertThat(migrated).isEqualTo(2);
            softly.assertThat(mongoTemplate.getCollection("pictures").countDocuments(
                    new Document("content", new Document("$exists", true)))).as("pictures with inline bytes").isZero();
            softly.assertThat(mongoTemplate.getCollection("picturecontent").countDocuments()).isEqualTo(2);
            softly.assertThat(mongoTemplate.findById("a", PictureData.class).imageBytes()).containsExactly(1, 2);
            softly.assertThat(mongoTemplate.findById("b", PictureData.class).imageBytes()).containsExactly(3);
            softly.assertThat(mongoTemplate.findById("a", PictureData.class).getContentType()).isEqualTo("image/png");
        });
    }

    @Test
    void migrate_isRepeatable() {
        insertLegacyPicture("a", new byte[] {1, 2});
        migration.migrate();

        int second = migration.migrate();

        assertThat(second).isZero();
        assertThat(mongoTemplate.getCollection("picturecontent").countDocuments()).isEqualTo(1);
    }

    @Test
    void migrate_leavesPicturesWithoutInlineBytesAlone() {
        mongoTemplate.getCollection("pictures").insertOne(new Document("_id", "empty").append("name", "empty")
                .append("_class", PictureData.class.getName()));

        assertThat(migration.migrate()).isZero();
        assertThat(mongoTemplate.getCollection("picturecontent").countDocuments()).isZero();
    }
}
