package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.convert.LazyLoadingProxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureContentData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.storage.mongo.CascadeDeleteHelper;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.repository.PictureContentRepository;
import com.pdg.adventure.server.storage.repository.PictureRepository;

/**
 * PictureService against a real (embedded) MongoDB: loading an adventure must not load the image bytes, and the
 * editor works on a picture whose content is a lazy proxy - unlike the mocks of PictureServiceTest.
 */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
                 CascadeDeleteHelper.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class PictureServiceMongoTest {

    @Autowired
    private MongoTemplate mongoTemplate;
    @Autowired
    private PictureRepository pictureRepository;
    @Autowired
    private PictureContentRepository contentRepository;
    @Autowired
    private CascadeDeleteHelper cascadeDeleteHelper;

    private PictureService service;
    private AdventureData adventure;
    private PictureData savedPicture;

    @BeforeEach
    void saveAnAdventureWithOnePicture() {
        mongoTemplate.getDb().drop();
        service = new PictureService(pictureRepository, contentRepository, cascadeDeleteHelper);
        savedPicture = new PictureData();
        savedPicture.setName("treasure");
        savedPicture.setContentType("image/png");
        service.save(savedPicture, new byte[] {1, 2, 3});
        adventure = new AdventureData();
        adventure.getPictureData().put(savedPicture.getId(), savedPicture);
        mongoTemplate.save(adventure);
    }

    private PictureData reloadedPicture() {
        // exactly what the editor holds: loaded with the adventure, its content still a lazy proxy
        return mongoTemplate.findById(adventure.getId(), AdventureData.class).getPictureData()
                            .get(savedPicture.getId());
    }

    @Test
    void loadingAnAdventure_doesNotLoadTheImageBytes() {
        PictureData loaded = reloadedPicture();

        assertThat(loaded.getPictureContent()).isInstanceOf(LazyLoadingProxy.class);
        assertThat(loaded.getLegacyContent()).isNull();
        assertThat(loaded.imageBytes()).containsExactly(1, 2, 3);
    }

    @Test
    void thePictureDocument_holdsNoBytes() {
        Document stored = mongoTemplate.getCollection("pictures").find().first();

        assertThat(stored).isNotNull();
        assertThat(stored.get("content")).as("no inline bytes").isNull();
        assertThat(mongoTemplate.findAll(PictureContentData.class)).hasSize(1);
    }

    @Test
    void replacingTheFileOfASavedPicture_updatesTheSameContentDocument() {
        PictureData loaded = reloadedPicture();

        service.save(loaded, new byte[] {9, 9});

        PictureData afterwards = reloadedPicture();
        assertSoftly(softly -> {
            softly.assertThat(mongoTemplate.findAll(PictureContentData.class)).as("content documents").hasSize(1);
            softly.assertThat(afterwards.imageBytes()).as("new bytes").containsExactly(9, 9);
            softly.assertThat(afterwards.getPictureContent().getId()).as("same content document")
                  .isEqualTo(savedPicture.getPictureContent().getId());
        });
    }

    @Test
    void renamingASavedPictureWithoutANewFile_keepsItsContent() {
        PictureData loaded = reloadedPicture();
        loaded.setName("renamed");

        service.save(loaded, null);

        PictureData afterwards = reloadedPicture();
        assertSoftly(softly -> {
            softly.assertThat(afterwards.getName()).isEqualTo("renamed");
            softly.assertThat(afterwards.imageBytes()).containsExactly(1, 2, 3);
            softly.assertThat(mongoTemplate.findAll(PictureContentData.class)).hasSize(1);
        });
    }

    @Test
    void deletingAPicture_deletesItsContentDocument() {
        service.delete(savedPicture.getId());

        assertThat(mongoTemplate.findAll(PictureData.class)).isEmpty();
        assertThat(mongoTemplate.findAll(PictureContentData.class)).isEmpty();
    }

    @Test
    void aPictureStoredBeforeTheSplit_stillLoadsWithItsInlineBytes() {
        Document legacy = new Document("_id", "legacy-1").append("name", "old").append("contentType", "image/png")
                                                         .append("content", new Binary(new byte[] {4, 5, 6}))
                                                         .append("_class", PictureData.class.getName());
        mongoTemplate.getCollection("pictures").insertOne(legacy);

        PictureData loaded = mongoTemplate.findById("legacy-1", PictureData.class);

        assertThat(loaded).isNotNull();
        assertThat(loaded.imageBytes()).containsExactly(4, 5, 6);
    }

    @Test
    void savingALegacyPicture_movesItsBytesToAContentDocument() {
        Document legacy = new Document("_id", "legacy-1").append("name", "old").append("contentType", "image/png")
                                                         .append("content", new Binary(new byte[] {4, 5, 6}))
                                                         .append("_class", PictureData.class.getName());
        mongoTemplate.getCollection("pictures").insertOne(legacy);
        PictureData loaded = mongoTemplate.findById("legacy-1", PictureData.class);

        service.save(loaded, null);

        Document stored = mongoTemplate.getCollection("pictures").find(new Document("_id", "legacy-1")).first();
        assertSoftly(softly -> {
            softly.assertThat(stored.get("content")).as("inline bytes are gone").isNull();
            softly.assertThat(mongoTemplate.findById("legacy-1", PictureData.class).imageBytes())
                  .containsExactly(4, 5, 6);
            softly.assertThat(mongoTemplate.findAll(PictureContentData.class)).hasSize(2);
        });
    }
}
