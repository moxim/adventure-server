package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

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

        ExportFormatUpgrades.upgrade(1, Map.of("locations", List.of(location)));

        assertThat(carried).containsEntry("_class", "condition.Carried").containsEntry("thingId", "i1")
                           .doesNotContainKey("itemId");
    }

    @Test
    void leavesTheCurrentVersionAlone() {
        Document carried = oldCarried();

        ExportFormatUpgrades.upgrade(AdventureExporter.FORMAT_VERSION, Map.of("items", List.of(carried)));

        assertThat(carried).isEqualTo(oldCarried());
    }
}
