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

import java.util.List;

/**
 * Stores every action and condition under its type alias and with the renamed reference fields
 * (see {@link ActionConditionDocumentUpgrade}). Runs at startup, before the other migrations, and can run again at any
 * time: documents already upgraded are not written.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ActionConditionAliasMigration implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(ActionConditionAliasMigration.class);

    /** The collections whose documents can hold commands, and so actions and conditions. */
    private static final List<String> COLLECTIONS = List.of("adventures", "locations", "items", "containers");
    private static final String ID = "_id";

    private final MongoTemplate mongoTemplate;

    public ActionConditionAliasMigration(MongoTemplate aMongoTemplate) {
        mongoTemplate = aMongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrate();
    }

    /** @return how many actions and conditions were changed */
    public int migrate() {
        int changed = 0;
        for (String name : COLLECTIONS) {
            MongoCollection<Document> collection = mongoTemplate.getCollection(name);
            for (Document document : collection.find()) {
                int changedHere = ActionConditionDocumentUpgrade.upgrade(document);
                if (changedHere > 0) {
                    collection.replaceOne(new Document(ID, document.get(ID)), document);
                    changed += changedHere;
                }
            }
        }
        if (changed > 0) {
            LOG.info("Stored {} actions and conditions under their type alias and renamed fields", changed);
        }
        return changed;
    }
}
