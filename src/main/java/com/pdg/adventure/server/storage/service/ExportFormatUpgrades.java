package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.pdg.adventure.server.storage.service.AdventureDocumentGraph.ADVENTURES;
import static com.pdg.adventure.server.storage.service.AdventureDocumentGraph.ID;
import static com.pdg.adventure.server.storage.service.AdventureDocumentGraph.key;

/**
 * Brings the documents of an export file written in an older format up to {@link AdventureExporter#FORMAT_VERSION},
 * one version step at a time. A change to the stored form adds one step here and bumps the format version.
 */
final class ExportFormatUpgrades {
    private static final Logger LOG = LoggerFactory.getLogger(ExportFormatUpgrades.class);

    /** Step {@code i} upgrades format {@code i + 1} to {@code i + 2}. */
    private static final List<Consumer<Map<String, List<Document>>>> STEPS = List.of(
            // 1 → 2: actions and conditions stored under their type alias, reference fields renamed
            someDocuments -> someDocuments.values().forEach(ActionConditionDocumentUpgrade::upgrade),
            // 2 → 3: locations, containers and items stored inside the adventure document
            ExportFormatUpgrades::embedOwnedDocuments,
            // 3 → 4: items that are not placed; older files have none
            _ -> { });

    private ExportFormatUpgrades() {
    }

    /**
     * @throws EmbeddingException if a location, container or item is missing in the documents, referenced more than
     *                            once or nested too deep
     */
    static void upgrade(int aFileVersion, Map<String, List<Document>> someDocuments) {
        for (int version = aFileVersion; version < AdventureExporter.FORMAT_VERSION; version++) {
            STEPS.get(version - 1).accept(someDocuments);
        }
    }

    /** The lookup is in the file only: what the file does not contain must not come from the database. */
    private static void embedOwnedDocuments(Map<String, List<Document>> someDocuments) {
        Map<String, Document> owned = new HashMap<>();
        OwnedDocuments.COLLECTIONS.forEach(collection -> someDocuments.getOrDefault(collection, List.of()).forEach(
                document -> owned.put(key(collection, document.get(ID)), document)));

        Document adventure = OwnedDocuments.embed(
                someDocuments.get(ADVENTURES).getFirst(),
                reference -> owned.remove(key(reference.getCollectionName(), reference.getId())));
        if (!owned.isEmpty()) {
            LOG.warn("Left out of the import, because the adventure does not refer to them: {}", owned.keySet());
        }
        someDocuments.put(ADVENTURES, List.of(adventure));
        someDocuments.keySet().removeAll(OwnedDocuments.COLLECTIONS);
    }
}
