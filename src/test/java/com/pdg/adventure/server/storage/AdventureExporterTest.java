package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureExporter;
import com.pdg.adventure.server.storage.service.BuilderVersion;
import com.pdg.adventure.server.storage.service.EmbeddedKeys;
import com.pdg.adventure.server.testhelper.StoredAdventures;
import com.pdg.adventure.server.testhelper.TestSupporter;

@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class AdventureExporterTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureData original;
    private AdventureExporter exporter;

    @BeforeEach
    void saveOriginalAdventure() {
        mongoTemplate.getDb().drop();
        original = TestSupporter.createSampleAdventure("Original");
        TestSupporter.save(mongoTemplate, original);
        exporter = new AdventureExporter(mongoTemplate, BuilderVersion.of("1.2.3"));
    }

    private Document exportedEnvelope() {
        byte[] json = exporter.export(original.getId());
        return Document.parse(new String(json, StandardCharsets.UTF_8));
    }

    @Test
    void writesFormatThree() {
        String json = new String(exporter.export(original.getId()), StandardCharsets.UTF_8);

        assertThat(Document.parse(json).getInteger("formatVersion")).isEqualTo(3);
        assertThat(json).doesNotContain("com.pdg.adventure.model.action.", "com.pdg.adventure.model.condition.");
    }

    @Test
    void exportWritesTheEnvelopeHeader() {
        Document envelope = exportedEnvelope();

        assertSoftly(softly -> {
            softly.assertThat(envelope.getString("format")).isEqualTo("adventurebuilder-adventure");
            softly.assertThat(envelope.getInteger("formatVersion")).isEqualTo(3);
            softly.assertThat(envelope.getString("builderVersion")).isEqualTo("1.2.3");
            softly.assertThat(envelope.getString("exportedAt")).isNotBlank();
        });
    }

    @Test
    void exportHoldsTheWholeGraphUnderItsCollections() {
        Document documents = exportedEnvelope().get("documents", Document.class);

        assertSoftly(softly -> {
            softly.assertThat(documents.keySet()).containsExactlyInAnyOrder(
                    "adventures", "pictures", "picturecontent", "vocabularies", "words");
            softly.assertThat(documents.getList("adventures", Document.class)).hasSize(1);
            softly.assertThat(EmbeddedKeys.of(documents.getList("adventures", Document.class).getFirst()))
                  .containsExactlyInAnyOrderElementsOf(EmbeddedKeys.of(mongoTemplate, original.getId())).hasSize(7);
            softly.assertThat(documents.getList("pictures", Document.class)).hasSize(1);
            softly.assertThat(documents.getList("picturecontent", Document.class)).hasSize(1);
            softly.assertThat(documents.getList("vocabularies", Document.class)).hasSize(1);
            softly.assertThat(documents.getList("words", Document.class)).hasSize(2);
            softly.assertThat(documents.getList("adventures", Document.class).getFirst().getString("_id"))
                  .isEqualTo(original.getId());
        });
    }

    @Test
    void exportKeepsPictureBytesAndReferencesTyped() {
        Document documents = exportedEnvelope().get("documents", Document.class);

        Document pictureContent = documents.getList("picturecontent", Document.class).getFirst();
        Document adventure = documents.getList("adventures", Document.class).getFirst();
        Document vocabularyReference = adventure.get("vocabularyData", Document.class);
        assertSoftly(softly -> {
            softly.assertThat(pictureContent.get("content", Binary.class).getData()).containsExactly(1, 2, 3);
            softly.assertThat(vocabularyReference.getString("$ref")).isEqualTo("vocabularies");
            softly.assertThat(adventure.getDate("createdAt")).isNotNull();
        });
    }

    @Test
    void exportOfAnUnknownAdventureFails() {
        assertThatThrownBy(() -> exporter.export("does-not-exist"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does-not-exist");
    }

    @Test
    void exportRefusesAnAdventureWhoseReferencesAreBroken() {
        mongoTemplate.getCollection("words").deleteOne(new Document());

        assertThatThrownBy(() -> exporter.export(original.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no longer exist");
    }

    @Test
    void anAdventureThatCouldNotBeConverted_isNotExported() {
        mongoTemplate.getDb().drop();
        StoredAdventures.insertFormatTwo(mongoTemplate);

        assertThatThrownBy(() -> exporter.export("adventure-nested"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("earlier builder");
    }
}
