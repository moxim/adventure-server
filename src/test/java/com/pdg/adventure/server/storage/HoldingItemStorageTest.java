package com.pdg.adventure.server.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.storage.mongo.MongoTypeAliasConfig;
import com.pdg.adventure.server.storage.mongo.UuidIdGenerationMongoEventListener;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/**
 * An item that holds things is an {@link ItemContainerData} among plain items in the list of the container it lies in.
 * Its class has to survive saving and loading the adventure.
 */
@DataMongoTest
@Import(value = {MongoTypeAliasConfig.class, UuidIdGenerationMongoEventListener.class,
                 de.flapdoodle.embed.mongo.spring.autoconfigure.EmbeddedMongoAutoConfiguration.class})
class HoldingItemStorageTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private AdventureService adventureService;
    private AdventureData adventure;
    private LocationData hall;

    @BeforeEach
    void setUp() {
        mongoTemplate.getDb().drop();
        adventureService = TestSupporter.adventureService(mongoTemplate);
        adventure = new AdventureData();
        hall = new LocationData();
        adventure.getLocationData().put(hall.getId(), hall);
    }

    @Test
    void aListOfPlainAndHoldingItems_loadsAgainWithTheHolderAndWhatItHolds() {
        ItemData lamp = new ItemData();
        ItemContainerData cat = new ItemContainerData("cat");
        ItemData coin = new ItemData();
        cat.getItems().add(coin);
        hall.getItemContainerData().getItems().add(lamp);
        hall.getItemContainerData().getItems().add(cat);

        ItemContainerData reloaded = savedAndReloaded();

        assertThat(reloaded.getItems()).extracting(ItemData::getId).containsExactly(lamp.getId(), cat.getId());
        assertThat(reloaded.getItems().getFirst().getClass()).isEqualTo(ItemData.class);
        assertThat(reloaded.getItems().get(1)).isInstanceOfSatisfying(
                ItemContainerData.class,
                holder -> assertThat(holder.getItems()).extracting(ItemData::getId).containsExactly(coin.getId()));
    }

    @Test
    void changingAnItemsForm_keepsItInItsPlaceBothWays() {
        ItemContainerData bag = new ItemContainerData("bag");
        ItemData before = new ItemData();
        ItemData cat = new ItemData();
        cat.setWeight(7);
        bag.getItems().add(before);
        bag.getItems().add(cat);
        hall.getItemContainerData().getItems().add(bag);
        savedAndReloaded();

        // what the item editor does: replace the item by its other form in the container it lies in, then save
        ItemContainerData holder = new ItemContainerData("cat");
        cat.copyAttributesTo(holder);
        bag.getItems().set(1, holder);

        ItemData reloadedHolder = secondHeldByTheBag();
        assertThat(reloadedHolder).isInstanceOf(ItemContainerData.class);
        assertThat(reloadedHolder.getId()).isEqualTo(cat.getId());
        assertThat(reloadedHolder.getWeight()).isEqualTo(7);

        ItemData plain = new ItemData();
        holder.copyAttributesTo(plain);
        bag.getItems().set(1, plain);

        ItemData reloadedPlain = secondHeldByTheBag();
        assertThat(reloadedPlain.getClass()).isEqualTo(ItemData.class);
        assertThat(reloadedPlain.getId()).isEqualTo(cat.getId());
        assertThat(reloadedPlain.getWeight()).isEqualTo(7);
    }

    /** What lies in the hall after saving the adventure and loading it again. */
    private ItemContainerData savedAndReloaded() {
        adventureService.saveAdventureData(adventure);
        return adventureService.findAdventureById(adventure.getId()).orElseThrow().getLocationData().get(hall.getId())
                               .getItemContainerData();
    }

    private ItemData secondHeldByTheBag() {
        ItemContainerData bag = (ItemContainerData) savedAndReloaded().getItems().getFirst();
        assertThat(bag.getItems()).hasSize(2);
        return bag.getItems().get(1);
    }
}
