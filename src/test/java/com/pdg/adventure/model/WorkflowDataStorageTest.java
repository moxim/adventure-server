package com.pdg.adventure.model;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The names of the tables in stored adventures and in export files. They must not follow renames in the Java
 * code, or existing adventures would load with empty tables.
 */
class WorkflowDataStorageTest {

    private MappingMongoConverter converter;

    @BeforeEach
    void setUp() {
        MongoCustomConversions conversions = new MongoCustomConversions(List.of());
        MongoMappingContext context = new MongoMappingContext();
        context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
        context.afterPropertiesSet();
        converter = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
        converter.setCustomConversions(conversions);
        converter.afterPropertiesSet();
    }

    @Test
    void theTablesAreStoredUnderTheirEstablishedNames() {
        Document stored = new Document();

        converter.write(new WorkflowData(), stored);

        assertThat(stored.keySet()).contains("commands", "interceptorCommands", "arrivalProcesses", "subWorkflows");
    }

    @Test
    void aStoredAdventure_loadsItsThreeTables() {
        Document row = new Document("commandDescription", new Document());
        Document stored = new Document("commands", List.of(row, row, row))
                .append("interceptorCommands", List.of(row, row))
                .append("arrivalProcesses", List.of(row));

        WorkflowData loaded = converter.read(WorkflowData.class, stored);
        assertThat(loaded.getSubWorkflows()).isEmpty();

        Document written = new Document();
        converter.write(loaded, written);
        assertThat(written.getList("commands", Object.class)).hasSize(3);
        assertThat(written.getList("interceptorCommands", Object.class)).hasSize(2);
        assertThat(written.getList("arrivalProcesses", Object.class)).hasSize(1);
    }

    @Test
    void aStoredSubWorkflow_isFoundByItsId() {
        Document row = new Document("commandDescription", new Document());
        Document table = new Document("_id", "table-1").append("name", "wizard moves").append("commands", List.of(row));
        Document stored = new Document("subWorkflows", List.of(table));

        WorkflowData loaded = converter.read(WorkflowData.class, stored);

        assertThat(loaded.findSubWorkflow("table-1")).hasValueSatisfying(found -> {
            assertThat(found.getName()).isEqualTo("wizard moves");
            assertThat(found.getCommands()).hasSize(1);
        });
        assertThat(loaded.findSubWorkflow("table-2")).isEmpty();
    }
}
