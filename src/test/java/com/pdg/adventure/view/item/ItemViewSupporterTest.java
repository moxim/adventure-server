package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;

/** The item list of one location, as {@link ItemsMenuView} shows it. */
class ItemViewSupporterTest extends BrowserlessTest {

    @Test
    void deletingTheSelectedItem_leavesNothingToEdit() {
        VocabularyData vocabulary = new VocabularyData();
        ItemData sword = TestSupporter.createItem("item-1", "sword", vocabulary);
        LocationData location = TestSupporter.createLocation("location-1", sword,
                TestSupporter.createItem("item-2", "torch", vocabulary));
        AdventureData adventure = TestSupporter.createAdventure("adventure-1", vocabulary, location);
        Div container = new Div();
        Button edit = new Button("Edit Item");
        edit.setEnabled(false);
        UI.getCurrent().add(edit, container);
        ItemViewSupporter supporter = new ItemViewSupporter(mock(AdventureService.class), adventure,
                                                            location.getItemContainerData(), container, edit);
        Grid<ItemData> grid = supporter.fillGUI();
        grid.select(sword);
        assertThat(edit.isEnabled()).isTrue();

        supporter.confirmDeleteListedItem(sword);
        test(find(ConfirmDialog.class).single()).confirm();

        assertThat(location.getItemContainerData().getItems()).extracting(ItemData::getId).containsExactly("item-2");
        assertThat(edit.isEnabled()).isFalse();
        assertThat(supporter.getTargetItemId()).isNull();
    }

    @Test
    void movingAnItemElsewhere_removesItsRow() {
        VocabularyData vocabulary = new VocabularyData();
        ItemData sword = TestSupporter.createItem("item-1", "sword", vocabulary);
        LocationData location = TestSupporter.createLocation("location-1", sword,
                TestSupporter.createItem("item-2", "torch", vocabulary));
        AdventureData adventure = TestSupporter.createAdventure("adventure-1", vocabulary, location);
        AdventureService service = mock(AdventureService.class);
        Div container = new Div();
        Button edit = new Button("Edit Item");
        UI.getCurrent().add(edit, container);
        ItemViewSupporter supporter = new ItemViewSupporter(service, adventure, location.getItemContainerData(),
                                                            container, edit);
        supporter.fillGUI().select(sword);

        supporter.openMoveDialog(sword);
        MoveItemDialog dialog = find(MoveItemDialog.class).single();
        test(find(ComboBox.class, dialog).single()).selectItem("your pocket");
        test(find(Button.class, dialog).withText("Move").single()).click();

        Grid<?> grid = find(Grid.class, container).single();
        assertThat(test(grid).size()).isEqualTo(1);
        assertThat(edit.isEnabled()).isFalse();
        assertThat(adventure.getPlayerPocket().getItems()).containsExactly(sword);
        verify(service).saveAdventureData(adventure);
    }
}
