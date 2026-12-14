package com.pdg.adventure.server.storage.service;

import org.bson.Document;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Brings the documents of an export file written in an older format up to {@link AdventureExporter#FORMAT_VERSION},
 * one version step at a time. A change to the stored form adds one step here and bumps the format version.
 */
final class ExportFormatUpgrades {

    /** Step {@code i} upgrades format {@code i + 1} to {@code i + 2}. */
    private static final List<Consumer<Map<String, List<Document>>>> STEPS = List.of(
            // 1 → 2: actions and conditions stored under their type alias, reference fields renamed
            someDocuments -> someDocuments.values().forEach(ActionConditionDocumentUpgrade::upgrade));

    private ExportFormatUpgrades() {
    }

    static void upgrade(int aFileVersion, Map<String, List<Document>> someDocuments) {
        for (int version = aFileVersion; version < AdventureExporter.FORMAT_VERSION; version++) {
            STEPS.get(version - 1).accept(someDocuments);
        }
    }
}
