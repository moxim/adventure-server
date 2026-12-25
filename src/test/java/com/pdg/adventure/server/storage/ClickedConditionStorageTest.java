package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;

/** Clicked conditions stored when they named a single cell (x and y only) must keep meaning that cell. */
@DataMongoTest
@Import({MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
         de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class ClickedConditionStorageTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void aConditionStoredWithASingleCell_loadsAsTheAreaOfThatCell() {
        Document stored = new Document("_class", "condition.Clicked").append("x", 3).append("y", 4);

        ClickedConditionData loaded = mongoTemplate.getConverter().read(ClickedConditionData.class, stored);

        assertThat(loaded.getX0()).isEqualTo(3);
        assertThat(loaded.getY0()).isEqualTo(4);
        assertThat(loaded.getX1()).isEqualTo(3);
        assertThat(loaded.getY1()).isEqualTo(4);
    }

    @Test
    void anArea_survivesASaveAndReload_andKeepsTheStoredNamesOfItsFirstCorner() {
        ClickedConditionData area = new ClickedConditionData();
        area.setX0(3);
        area.setY0(4);
        area.setX1(6);
        area.setY1(8);

        Document stored = new Document();
        mongoTemplate.getConverter().write(area, stored);
        ClickedConditionData loaded = mongoTemplate.getConverter().read(ClickedConditionData.class, stored);

        assertThat(stored).containsEntry("x", 3).containsEntry("y", 4).containsEntry("x1", 6).containsEntry("y1", 8);
        assertThat(loaded.getX0()).isEqualTo(3);
        assertThat(loaded.getY0()).isEqualTo(4);
        assertThat(loaded.getX1()).isEqualTo(6);
        assertThat(loaded.getY1()).isEqualTo(8);
    }
}
