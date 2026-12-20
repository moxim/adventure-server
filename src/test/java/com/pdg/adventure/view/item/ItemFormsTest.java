package com.pdg.adventure.view.item;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.server.testhelper.TestSupporter;

class ItemFormsTest {

    private VocabularyData vocabulary;
    private ItemData lamp;
    private LocationData hall;
    private AdventureData adventure;

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        lamp.setWeight(3);
        lamp.setLumen(40);
        hall = TestSupporter.createLocation("hall", lamp);
        adventure = TestSupporter.createAdventure("adventure", vocabulary, hall);
    }

    private ItemContainerData bag() {
        ItemContainerData bag = new ItemContainerData("bag");
        TestSupporter.createItem("bag", "bag", vocabulary).copyAttributesTo(bag);
        hall.getItemContainerData().getItems().add(bag);
        return bag;
    }

    @Test
    void tickingHolding_makesAContainerWithTheSameIdAndAttributes() {
        ItemViewModel model = new ItemViewModel(lamp, "hall");
        model.setCanHoldThings(true);
        model.setMaxThings(4);
        model.setMaxWeight(10);

        ItemData form = ItemForms.inChosenForm(lamp, model);

        assertThat(form).isInstanceOf(ItemContainerData.class);
        ItemContainerData holder = (ItemContainerData) form;
        assertThat(holder.getId()).isEqualTo("lamp");
        assertThat(holder.getDescriptionData()).isSameAs(lamp.getDescriptionData());
        assertThat(holder.getWeight()).isEqualTo(3);
        assertThat(holder.getLumen()).isEqualTo(40);
        assertThat(holder.getMaxSize()).isEqualTo(4);
        assertThat(holder.getMaxWeight()).isEqualTo(10);
    }

    @Test
    void unticking_makesAPlainItem() {
        ItemContainerData bag = bag();
        ItemViewModel model = new ItemViewModel(bag, "hall");
        model.setCanHoldThings(false);

        ItemData form = ItemForms.inChosenForm(bag, model);

        assertThat(form).isNotInstanceOf(ItemContainerData.class);
        assertThat(form.getId()).isEqualTo("bag");
        assertThat(form.getDescriptionData()).isSameAs(bag.getDescriptionData());
    }

    @Test
    void anUnchangedForm_isTheSameObject() {
        assertThat(ItemForms.inChosenForm(lamp, new ItemViewModel(lamp, "hall"))).isSameAs(lamp);
        ItemContainerData bag = bag();
        assertThat(ItemForms.inChosenForm(bag, new ItemViewModel(bag, "hall"))).isSameAs(bag);
    }

    @Test
    void putInto_replacesTheItemInItsPlace() {
        ItemContainerData bag = bag();
        ItemContainerData container = hall.getItemContainerData();
        ItemData plainBag = new ItemData();
        bag.copyAttributesTo(plainBag);

        ItemForms.putInto(container, plainBag);

        assertThat(container.getItems()).containsExactly(lamp, plainBag);
    }

    @Test
    void putInto_appendsANewItem() {
        ItemContainerData container = hall.getItemContainerData();
        ItemData coin = TestSupporter.createItem("coin", "coin", vocabulary);

        ItemForms.putInto(container, coin);

        assertThat(container.getItems()).containsExactly(lamp, coin);
    }

    @Test
    void reasonToKeepHolding_namesTheThingsThenTheCommands() {
        ItemContainerData bag = bag();
        bag.getItems().add(TestSupporter.createItem("coin", "coin", vocabulary));
        bag.getItems().add(TestSupporter.createItem("key", "key", vocabulary));
        CommandData command = TestSupporter.createCommand("command", vocabulary);
        command.addAction(new MoveItemActionData("lamp", "bag"));
        adventure.getWorkflowData().getCommands().add(command);

        assertThat(ItemForms.reasonToKeepHolding(adventure, bag)).contains("it still holds 2 thing(s)");
        bag.getItems().clear();
        assertThat(ItemForms.reasonToKeepHolding(adventure, bag)).contains("1 command(s) use its contents");
    }

    @Test
    void anEmptyHolder_mayStop() {
        assertThat(ItemForms.reasonToKeepHolding(adventure, bag())).isEmpty();
        assertThat(ItemForms.reasonToKeepHolding(adventure, lamp)).isEmpty();
    }
}
