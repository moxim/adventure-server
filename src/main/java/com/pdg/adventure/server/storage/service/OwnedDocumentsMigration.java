package com.pdg.adventure.server.storage.service;

import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

import static com.pdg.adventure.server.storage.service.AdventureDocumentGraph.ADVENTURES;
import static com.pdg.adventure.server.storage.service.AdventureDocumentGraph.ID;
import static com.pdg.adventure.server.storage.service.AdventureDocumentGraph.key;

/**
 * Moves the locations, containers and items that earlier builders stored in collections of their own into their
 * adventures (see {@link OwnedDocuments}). Runs at startup, after the actions and conditions have their aliases, and
 * can run again at any time: a run that was cut off is finished by the next one.
 * <p>
 * An old document is only deleted once an adventure holds it, and never while an adventure that could not be converted
 * still refers to it.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class OwnedDocumentsMigration implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(OwnedDocumentsMigration.class);

    private final MongoTemplate mongoTemplate;
    private final AdventureDocumentGraph graph;

    public OwnedDocumentsMigration(MongoTemplate aMongoTemplate) {
        mongoTemplate = aMongoTemplate;
        graph = new AdventureDocumentGraph(aMongoTemplate);
    }

    @Override
    public void run(ApplicationArguments args) {
        migrate();
    }

    /** @return how many adventures were converted */
    public int migrate() {
        int converted = 0;
        for (Document adventure : mongoTemplate.getCollection(ADVENTURES).find()) {
            if (OwnedDocuments.hasReferences(adventure) && convert(adventure)) {
                converted++;
            }
        }
        int deleted = deleteEmbeddedDocuments();
        if (converted > 0 || deleted > 0) {
            LOG.info("Moved the locations, containers and items of {} adventures into them; deleted {} old documents",
                     converted, deleted);
        }
        return converted;
    }

    // An adventure that could not be converted opens through its old references and is converted by its next save; that
    // save drops a dangling entry and stores an item referenced twice as two. It does not open if its map of locations
    // has two or more entries and one of them is missing: Spring Data throws on such a map.
    private boolean convert(Document anAdventure) {
        try {
            Document embedded = OwnedDocuments.embed(
                    anAdventure, reference -> mongoTemplate.getCollection(reference.getCollectionName())
                                                           .find(new Document(ID, reference.getId())).first());
            mongoTemplate.getCollection(ADVENTURES).replaceOne(new Document(ID, anAdventure.get(ID)), embedded);
            return true;
        } catch (RuntimeException e) {
            LOG.error("Could not move the locations, containers and items of adventure {} ('{}') into it",
                      anAdventure.get(ID), anAdventure.get("title"), e);
            return false;
        }
    }

    /** Works on what the database holds now, so it also cleans up after a run that was cut off. */
    private int deleteEmbeddedDocuments() {
        Set<String> embedded = new HashSet<>();
        Set<String> stillReferenced = new HashSet<>();
        for (Document adventure : mongoTemplate.getCollection(ADVENTURES).find()) {
            OwnedDocuments.embeddedIn(adventure)
                          .forEach(owned -> embedded.add(key(owned.collection(), owned.document().get(ID))));
            if (OwnedDocuments.hasReferences(adventure)) {
                graph.collectReachableDocuments(adventure).forEach((collection, documents) -> documents.forEach(
                        document -> stillReferenced.add(key(collection, document.get(ID)))));
            }
        }

        int deleted = 0;
        Set<String> existing = mongoTemplate.getCollectionNames();
        for (String name : OwnedDocuments.COLLECTIONS) {
            if (existing.contains(name)) {
                deleted += deleteEmbeddedDocuments(name, embedded, stillReferenced);
            }
        }
        return deleted;
    }

    private int deleteEmbeddedDocuments(String aCollection, Set<String> anEmbedded, Set<String> aStillReferenced) {
        MongoCollection<Document> collection = mongoTemplate.getCollection(aCollection);
        int deleted = 0;
        for (Document document : collection.find().projection(new Document(ID, 1))) {
            String key = key(aCollection, document.get(ID));
            if (aStillReferenced.contains(key)) {
                continue;
            }
            if (anEmbedded.contains(key)) {
                collection.deleteOne(new Document(ID, document.get(ID)));
                deleted++;
            } else {
                LOG.warn("No adventure holds or refers to {}; it is left where it is", key);
            }
        }
        if (collection.countDocuments() == 0) {
            collection.drop();
        }
        return deleted;
    }
}
