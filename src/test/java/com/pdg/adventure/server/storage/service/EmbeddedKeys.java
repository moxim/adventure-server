package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/** Lets the tests of other packages see which locations, containers and items the stored adventures hold. */
public final class EmbeddedKeys {
    private EmbeddedKeys() {
        // don't instantiate me
    }

    /** The "collection/id" of every location, container and item in the adventure document. */
    public static List<String> of(Document anAdventure) {
        return OwnedDocuments.embeddedIn(anAdventure).stream()
                             .map(owned -> owned.collection() + "/" + owned.document().get("_id")).toList();
    }

    /** The same for a stored adventure. */
    public static List<String> of(MongoTemplate aMongoTemplate, String anAdventureId) {
        return of(aMongoTemplate.getCollection("adventures").find(new Document("_id", anAdventureId)).first());
    }

    /** The same for all stored adventures together. */
    public static List<String> ofAll(MongoTemplate aMongoTemplate) {
        List<String> result = new ArrayList<>();
        aMongoTemplate.getCollection("adventures").find().forEach(adventure -> result.addAll(of(adventure)));
        return result;
    }
}
