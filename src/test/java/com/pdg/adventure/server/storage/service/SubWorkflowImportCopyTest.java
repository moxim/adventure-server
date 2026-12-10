package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Import and duplication renumber documents only: a CALL has to keep pointing at its sub-workflow. */
class SubWorkflowImportCopyTest {

    @Test
    void copyWithNewIds_keepsTheIdsOfSubWorkflowsAndTheCallsToThem() {
        Document call = new Document("subWorkflowId", "table-1");
        Document table = new Document("_id", "table-1")
                .append("commands", List.of(new Document("actions", List.of(call))));
        Document adventure = new Document("_id", "adventure-1")
                .append("workflowData", new Document("subWorkflows", List.of(table)));

        Document copy = AdventureDocumentGraph.copyWithNewIds(Map.of("adventures", List.of(adventure)))
                                              .get("adventures").getFirst();

        assertThat(copy.getString("_id")).isNotEqualTo("adventure-1");
        Document copiedTable = copy.get("workflowData", Document.class)
                                   .getList("subWorkflows", Document.class).getFirst();
        assertThat(copiedTable.getString("_id")).isEqualTo("table-1");
        Document copiedCall = copiedTable.getList("commands", Document.class).getFirst()
                                         .getList("actions", Document.class).getFirst();
        assertThat(copiedCall.getString("subWorkflowId")).isEqualTo("table-1");
    }
}
