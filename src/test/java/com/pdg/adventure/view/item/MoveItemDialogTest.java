package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.view.support.ItemTree;

/** Moving an item of the hall, where a bag with a coin and a lamp lie, to another place. */
class MoveItemDialogTest extends BrowserlessTest {

    private AdventureData adventure;
    private LocationData hall;
    private LocationData cave;
    private ItemContainerData bag;
    private ItemData lamp;
    private List<String> calls;
    private MoveItemDialog dialog;

    @BeforeEach
    void setUp() {
        VocabularyData vocabulary = new VocabularyData();
        bag = new ItemContainerData("bag");
        TestSupporter.createItem("bag", "bag", vocabulary).copyAttributesTo(bag);
        bag.getItems().add(TestSupporter.createItem("coin", "coin", vocabulary));
        lamp = TestSupporter.createItem("lamp", "lamp", vocabulary);
        hall = TestSupporter.createLocation("hall", bag, lamp);
        cave = TestSupporter.createLocation("cave");
        adventure = TestSupporter.createAdventure("adv-1", vocabulary, hall, cave);
        calls = new ArrayList<>();
    }

    private void open(ItemData anItem, Runnable aSave) {
        dialog = new MoveItemDialog(adventure, new ItemTree.Placed(anItem, hall.getItemContainerData()), aSave,
                                    () -> calls.add("refresh"));
        dialog.open();
    }

    private void open(ItemData anItem) {
        open(anItem, () -> calls.add("save"));
    }

    @SuppressWarnings("unchecked")
    private ComboBox<ItemPlacement.Place> destination() {
        return find(ComboBox.class, dialog).withCaption("Destination").single();
    }

    private Button button(String aText) {
        return find(Button.class, dialog).withText(aText).single();
    }

    private void choose(String aLabel) {
        test(destination()).selectItem(aLabel);
    }

    @Test
    void theHeaderNamesTheItem_andTheTextCountsWhatItHolds() {
        open(bag);
        assertThat(dialog.getHeaderTitle()).isEqualTo("Move 'bag' to…");
        assertThat(find(Paragraph.class, dialog).single().getText())
                .isEqualTo("It holds 1 thing(s), which move with it.");
        dialog.close();

        open(lamp);
        assertThat(dialog.getHeaderTitle()).isEqualTo("Move 'lamp' to…");
        assertThat(find(Paragraph.class, dialog).all()).isEmpty();
    }

    @Test
    void offersThePlacesTheItemCanGoTo() {
        open(bag);

        assertThat(test(destination()).getSuggestions()).containsExactly("Not placed", "your pocket", "cave");
    }

    @Test
    void move_isDisabledUntilADestinationIsChosen() {
        open(lamp);
        assertThat(button("Move").isEnabled()).isFalse();

        choose("cave");
        assertThat(button("Move").isEnabled()).isTrue();

        destination().setValue(null);
        assertThat(button("Move").isEnabled()).isFalse();
    }

    @Test
    void move_movesSavesClosesAndRefreshes() {
        open(bag, () -> {
            assertThat(cave.getItemContainerData().getItems()).containsExactly(bag);
            calls.add("save");
        });
        choose("cave");

        test(button("Move")).click();

        assertThat(hall.getItemContainerData().getItems()).containsExactly(lamp);
        assertThat(cave.getItemContainerData().getItems()).containsExactly(bag);
        assertThat(calls).containsExactly("save", "refresh");
        assertThat(dialog.isOpened()).isFalse();
    }

    @Test
    void aRefusedDestination_saysWhyInTheDialog_andSavesNothing() {
        cave.setMaxItems(0);
        open(lamp);
        choose("cave");

        test(button("Move")).click();

        assertThat(destination().isInvalid()).isTrue();
        assertThat(destination().getErrorMessage()).isEqualTo("'cave' already holds its maximum of 0 thing(s).");
        assertThat(dialog.isOpened()).isTrue();
        assertThat(calls).isEmpty();
        assertThat(hall.getItemContainerData().getItems()).containsExactly(bag, lamp);

        choose("your pocket");
        assertThat(destination().isInvalid()).isFalse();
    }

    @Test
    @ExpectedLogErrors(from = MoveItemDialog.class, value = "Could not move item bag")
    void aFailedSave_putsTheItemBack() {
        open(bag, () -> {
            throw new IllegalStateException("no database");
        });
        choose("cave");

        test(button("Move")).click();

        assertThat(hall.getItemContainerData().getItems()).containsExactly(bag, lamp);
        assertThat(cave.getItemContainerData().getItems()).isEmpty();
        assertThat(dialog.isOpened()).isTrue();
        assertThat(calls).isEmpty();
        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Could not move the item: no database");
    }

    @Test
    void cancel_changesNothing() {
        open(lamp);
        choose("cave");

        test(button("Cancel")).click();

        assertThat(dialog.isOpened()).isFalse();
        assertThat(calls).isEmpty();
        assertThat(hall.getItemContainerData().getItems()).containsExactly(bag, lamp);
    }
}
