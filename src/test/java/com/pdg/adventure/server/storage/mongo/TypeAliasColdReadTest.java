package com.pdg.adventure.server.storage.mongo;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.NotConditionData;

/**
 * A fresh context that has written nothing must still read documents stored under the type aliases:
 * a cached context in which another test already wrote these types would hide a missing alias registration.
 */
@DataMongoTest
@Import({MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
         de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class TypeAliasColdReadTest {

    private static final String ADVENTURE_ID = "cold-read-adventure";

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void insertRawAdventure() {
        mongoTemplate.getDb().drop();
        Document carried = new Document("_id", "c1").append("_class", "condition.Carried").append("thingId", "i1");
        Document not = new Document("_id", "n1").append("_class", "condition.Not").append("preCondition", carried);
        Document drop = new Document("_id", "a1").append("_class", "action.Drop").append("thingId", "i1");
        Document command = new Document("_id", "cmd1").append("actions", List.of(drop))
                                                      .append("preConditions", List.of(not));
        Document adventure = new Document("_id", ADVENTURE_ID)
                .append("_class", AdventureData.class.getName())
                .append("workflowData", new Document("commands", List.of(command)));
        mongoTemplate.getCollection("adventures").insertOne(adventure);
    }

    private CommandData storedCommand() {
        return mongoTemplate.findById(ADVENTURE_ID, AdventureData.class).getWorkflowData().getCommands().getFirst();
    }

    @Test
    void readsAnAliasedAction() {
        assertThat(storedCommand().getActions().getFirst())
                .isInstanceOfSatisfying(DropActionData.class, drop -> assertThat(drop.getThingId()).isEqualTo("i1"));
    }

    @Test
    void readsAnAliasedNegatedCondition() {
        assertThat(storedCommand().getPreConditions().getFirst())
                .isInstanceOfSatisfying(NotConditionData.class, not ->
                        assertThat(not.getPreCondition()).isInstanceOfSatisfying(CarriedConditionData.class,
                                carried -> assertThat(carried.getThingId()).isEqualTo("i1")));
    }
}
