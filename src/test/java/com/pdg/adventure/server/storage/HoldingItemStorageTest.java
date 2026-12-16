package com.pdg.adventure.server.storage;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.storage.mongo.CascadeSaveMongoEventListener;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/**
 * An item that holds things is stored as an {@link ItemContainerData}, in the containers collection, among plain items
 * in the list of the container it lies in.
 */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class, CascadeSaveMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class HoldingItemStorageTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureService adventureService;

    @BeforeEach
    void dropDatabase() {
        mongoTemplate.getDb().drop();
        adventureService = TestSupporter.adventureService(mongoTemplate);
    }

    @Test
    void aListOfPlainAndHoldingItems_loadsAgainWithTheHolderAndWhatItHolds() {
        LocationData hall = new LocationData();
        ItemData lamp = new ItemData();
        ItemContainerData cat = new ItemContainerData("cat");
        ItemData coin = new ItemData();
        cat.getItems().add(coin);
        mongoTemplate.save(lamp);
        mongoTemplate.save(cat);
        hall.getItemContainerData().getItems().add(lamp);
        hall.getItemContainerData().getItems().add(cat);
        mongoTemplate.save(hall);

        LocationData reloaded = mongoTemplate.findById(hall.getId(), LocationData.class);

        assertThat(reloaded.getItemContainerData().getItems()).extracting(ItemData::getId)
                                                             .containsExactly(lamp.getId(), cat.getId());
        assertThat(reloaded.getItemContainerData().getItems().get(1)).isInstanceOfSatisfying(
                ItemContainerData.class,
                holder -> assertThat(holder.getItems()).extracting(ItemData::getId).containsExactly(coin.getId()));
        assertThat(documentsWithId("containers", cat.getId())).isEqualTo(1);
        assertThat(documentsWithId("items", cat.getId())).isZero();
    }

    @Test
    void removeSupersededItem_deletesTheOldFormOnly() {
        ItemData lamp = new ItemData();
        lamp.setWeight(7);
        lamp.setContainable(true);
        mongoTemplate.save(lamp);
        ItemContainerData holder = new ItemContainerData("lamp");
        lamp.copyAttributesTo(holder);
        ItemData coin = new ItemData();
        holder.getItems().add(coin);
        mongoTemplate.save(holder);

        adventureService.removeSupersededItem(lamp);

        assertThat(holder.getId()).isEqualTo(lamp.getId());
        assertThat(holder.getWeight()).isEqualTo(7);
        assertThat(holder.isContainable()).isTrue();
        assertThat(holder.getDescriptionData()).isSameAs(lamp.getDescriptionData());
        assertThat(documentsWithId("items", lamp.getId())).isZero();
        assertThat(documentsWithId("containers", lamp.getId())).isEqualTo(1);
        assertThat(documentsWithId("items", coin.getId())).isEqualTo(1);
    }

    @Test
    void changingAnItemsForm_andSavingWhatContainsIt_keepsItInItsPlaceBothWays() {
        LocationData hall = new LocationData();
        ItemContainerData bag = new ItemContainerData("bag");
        ItemData cat = new ItemData();
        bag.getItems().add(cat);
        mongoTemplate.save(cat);
        mongoTemplate.save(bag);
        hall.getItemContainerData().getItems().add(bag);
        mongoTemplate.save(hall);

        // what the item editor does: save the new form, replace it in its parent, save, drop the old document
        ItemContainerData holder = new ItemContainerData("cat");
        cat.copyAttributesTo(holder);
        mongoTemplate.save(holder);
        bag.getItems().set(0, holder);
        mongoTemplate.save(hall);
        adventureService.removeSupersededItem(cat);

        assertThat(firstHeldBy(hall, bag)).isInstanceOf(ItemContainerData.class)
                                          .extracting(ItemData::getId).isEqualTo(cat.getId());

        ItemData plain = new ItemData();
        holder.copyAttributesTo(plain);
        mongoTemplate.save(plain);
        bag.getItems().set(0, plain);
        mongoTemplate.save(hall);
        adventureService.removeSupersededItem(holder);

        assertThat(firstHeldBy(hall, bag).getClass()).isEqualTo(ItemData.class);
        assertThat(firstHeldBy(hall, bag).getId()).isEqualTo(cat.getId());
        assertThat(documentsWithId("containers", cat.getId())).isZero();
    }

    private ItemData firstHeldBy(LocationData aLocation, ItemContainerData aHolder) {
        LocationData reloaded = mongoTemplate.findById(aLocation.getId(), LocationData.class);
        ItemContainerData holder = (ItemContainerData) reloaded.getItemContainerData().getItems().getFirst();
        assertThat(holder.getId()).isEqualTo(aHolder.getId());
        return holder.getItems().getFirst();
    }

    private long documentsWithId(String aCollection, String anId) {
        return mongoTemplate.getCollection(aCollection).countDocuments(new Document("_id", anId));
    }
}
