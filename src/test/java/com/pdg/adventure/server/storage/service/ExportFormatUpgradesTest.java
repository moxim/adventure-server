package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.testhelper.StoredAdventures;

/** Bringing the documents of an older export file up to the current format, one version step at a time. */
class ExportFormatUpgradesTest {

    private static Document oldCarried() {
        return new Document("_id", "c1").append("_class", "com.pdg.adventure.model.condition.CarriedConditionData")
                                        .append("itemId", "i1");
    }

    @Test
    void upgradesVersionOneToTwo() {
        Document carried = oldCarried();
        Document location = new Document("_id", "l1").append("commands", List.of(
                new Document("preConditions", List.of(carried))));

        Document adventure = new Document("_id", "a1")
                .append("locationData", new Document("l1", new Document("$ref", "locations").append("$id", "l1")));

        ExportFormatUpgrades.upgrade(1, new HashMap<>(Map.of("adventures", List.of(adventure),
                                                             "locations", List.of(location))));

        assertThat(carried).containsEntry("_class", "condition.Carried").containsEntry("thingId", "i1")
                           .doesNotContainKey("itemId");
    }

    @Test
    void leavesTheCurrentVersionAlone() {
        Document carried = oldCarried();

        ExportFormatUpgrades.upgrade(AdventureExporter.FORMAT_VERSION, Map.of("items", List.of(carried)));

        assertThat(carried).isEqualTo(oldCarried());
    }

    @Test
    void upgradesVersionTwoToThree() {
        Map<String, List<Document>> documents = StoredAdventures.formatTwoDocuments();
        documents.get("items").add(new Document("_id", "item-stray"));

        ExportFormatUpgrades.upgrade(2, documents);

        assertThat(documents).containsOnlyKeys("adventures", "pictures", "picturecontent", "sounds", "soundcontent",
                                               "vocabularies", "words");
        assertThat(EmbeddedKeys.of(documents.get("adventures").getFirst())).hasSize(10)
                                                                           .doesNotContain("items/item-stray");
    }

    @Test
    void versionThreeToFour_changesNothing() {
        Map<String, List<Document>> documents = StoredAdventures.formatTwoDocuments();
        ExportFormatUpgrades.upgrade(2, documents);
        Document adventure = documents.get("adventures").getFirst();
        Document before = Document.parse(adventure.toJson());

        ExportFormatUpgrades.upgrade(3, documents);

        assertThat(Document.parse(documents.get("adventures").getFirst().toJson())).isEqualTo(before);
    }
}
