package com.pdg.adventure.server.storage.service;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;

/** Bringing stored actions and conditions to their aliases and renamed reference fields at startup. */
@DataMongoTest
@Import({MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
         de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class ActionConditionAliasMigrationTest {

    private static final List<String> COLLECTIONS = List.of("adventures", "locations", "items", "containers");

    @Autowired
    private MongoTemplate mongoTemplate;

    private ActionConditionAliasMigration migration;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        migration = new ActionConditionAliasMigration(mongoTemplate);
    }

    private static Document increment(String anId) {
        return new Document("_id", anId)
                .append("_class", IncrementVariableActionData.class.getName())
                .append("name", "score").append("value", 2);
    }

    private static Document holder(String anId, Document anAction) {
        return new Document("_id", anId).append("_class", AdventureData.class.getName())
                .append("workflowData", new Document("commands",
                        List.of(new Document("_id", "cmd-" + anId).append("actions", List.of(anAction)))));
    }

    private Document storedAction(String aCollection, String anId) {
        return mongoTemplate.getCollection(aCollection).find(new Document("_id", anId)).first()
                            .get("workflowData", Document.class).getList("commands", Document.class).getFirst()
                            .getList("actions", Document.class).getFirst();
    }

    @Test
    void migratesEveryCollectionThatHoldsCommands() {
        COLLECTIONS.forEach(name -> mongoTemplate.getCollection(name).insertOne(holder(name, increment("a-" + name))));

        int migrated = migration.migrate();

        assertSoftly(softly -> {
            softly.assertThat(migrated).isEqualTo(4);
            COLLECTIONS.forEach(name -> softly.assertThat(storedAction(name, name)).as(name)
                                              .containsEntry("_class", "action.IncrementVariable")
                                              .containsEntry("variableName", "score"));
        });
    }

    @Test
    void loadsWithTheRenamedFieldsSet() {
        mongoTemplate.getCollection("adventures").insertOne(holder("adv", increment("a")));

        migration.migrate();

        AdventureData adventure = mongoTemplate.findById("adv", AdventureData.class);
        assertThat(adventure.getWorkflowData().getCommands().getFirst().getActions().getFirst())
                .isInstanceOfSatisfying(IncrementVariableActionData.class,
                                        action -> assertThat(action.getVariableName()).isEqualTo("score"));
    }

    @Test
    void secondRunChangesNothing() {
        mongoTemplate.getCollection("items").insertOne(holder("i", increment("a")));
        migration.migrate();

        assertThat(migration.migrate()).isZero();
    }
}
