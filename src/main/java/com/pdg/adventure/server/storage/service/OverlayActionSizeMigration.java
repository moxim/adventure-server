package com.pdg.adventure.server.storage.service;

import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

import com.pdg.adventure.model.action.OverlayActionData;

/**
 * Gives the Overlay actions stored when they covered a single cell (x, y and picture only) a width and a height of 1.
 * Runs at startup and can run again at any time: a size already stored is kept.
 * <p>
 * It works on the raw documents, because an action sits at any depth of the document that holds its command: in a
 * location, its exits, an item, or the adventure's workflow lists.
 */
@Component
public class OverlayActionSizeMigration implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(OverlayActionSizeMigration.class);

    /** The collections whose documents can hold commands, and so actions. */
    private static final List<String> COLLECTIONS = List.of("adventures", "locations", "items", "containers");
    private static final String ID = "_id";
    private static final String TYPE = "_class";
    private static final String OVERLAY_ALIAS = "action.Overlay";

    private final MongoTemplate mongoTemplate;

    public OverlayActionSizeMigration(MongoTemplate aMongoTemplate) {
        mongoTemplate = aMongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrate();
    }

    /** @return how many actions got a width or a height */
    public int migrate() {
        int changed = 0;
        for (String name : COLLECTIONS) {
            MongoCollection<Document> collection = mongoTemplate.getCollection(name);
            for (Document document : collection.find()) {
                int changedHere = addMissingSizes(document);
                if (changedHere > 0) {
                    collection.replaceOne(new Document(ID, document.get(ID)), document);
                    changed += changedHere;
                }
            }
        }
        if (changed > 0) {
            LOG.info("Added a width and height to {} overlay actions", changed);
        }
        return changed;
    }

    /** Completes every Overlay action at or below the node, and returns how many needed it. */
    private static int addMissingSizes(Object aNode) {
        return switch (aNode) {
            case Document document -> {
                int below = document.values().stream().mapToInt(OverlayActionSizeMigration::addMissingSizes).sum();
                yield isOverlayAction(document) && addSize(document) ? below + 1 : below;
            }
            case List<?> list -> list.stream().mapToInt(OverlayActionSizeMigration::addMissingSizes).sum();
            case null, default -> 0;
        };
    }

    /** Recognises both the type alias and the full class name stored before the aliases. */
    private static boolean isOverlayAction(Document aDocument) {
        Object type = aDocument.get(TYPE);
        return OVERLAY_ALIAS.equals(type) || OverlayActionData.class.getName().equals(type);
    }

    private static boolean addSize(Document anAction) {
        boolean widthAdded = anAction.putIfAbsent("width", 1) == null;
        boolean heightAdded = anAction.putIfAbsent("height", 1) == null;
        return widthAdded || heightAdded;
    }
}
