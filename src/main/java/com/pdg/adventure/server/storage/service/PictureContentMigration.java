package com.pdg.adventure.server.storage.service;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.model.PictureContentData;

/**
 * Moves the image bytes of pictures stored before the split - inline in the picture document, field {@code content} -
 * into documents of their own ({@code picturecontent}), so loading an adventure stops loading its images. Runs at
 * startup and can run again at any time: a picture without inline bytes is left alone.
 * <p>
 * It works on the raw documents, not on {@link com.pdg.adventure.model.PictureData}, so it moves what is stored
 * without any mapping in between. The content document gets the picture's id as its own, so a run that was cut off
 * between its two writes is simply repeated.
 */
@Component
public class PictureContentMigration implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(PictureContentMigration.class);

    static final String PICTURES = "pictures";
    static final String PICTURE_CONTENT = "picturecontent";
    private static final String ID = "_id";
    private static final String INLINE_BYTES = "content";

    private final MongoTemplate mongoTemplate;

    public PictureContentMigration(MongoTemplate aMongoTemplate) {
        mongoTemplate = aMongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrate();
    }

    /** @return how many pictures were moved */
    public int migrate() {
        MongoCollection<Document> pictures = mongoTemplate.getCollection(PICTURES);
        MongoCollection<Document> contents = mongoTemplate.getCollection(PICTURE_CONTENT);

        List<Object> ids = new ArrayList<>();
        pictures.find(new Document(INLINE_BYTES, new Document("$type", "binData")))
                .projection(new Document(ID, 1)).forEach(picture -> ids.add(picture.get(ID)));

        int moved = 0;
        for (Object id : ids) {
            Document picture = pictures.find(new Document(ID, id)).first();
            if (picture == null || picture.get(INLINE_BYTES) == null) {
                continue;
            }
            Document content = new Document(ID, id.toString()).append(INLINE_BYTES, picture.get(INLINE_BYTES))
                    .append("_class", PictureContentData.class.getName());
            contents.replaceOne(new Document(ID, id.toString()), content, new ReplaceOptions().upsert(true));
            pictures.updateOne(new Document(ID, id), new Document()
                    .append("$set", new Document("pictureContent",
                                                 new Document("$ref", PICTURE_CONTENT).append("$id", id.toString())))
                    .append("$unset", new Document(INLINE_BYTES, "")));
            moved++;
        }
        if (moved > 0) {
            LOG.info("Moved the image bytes of {} pictures to their own documents", moved);
        }
        return moved;
    }
}
