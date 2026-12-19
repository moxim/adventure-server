package com.pdg.adventure.view.item;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridContextMenu;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import lombok.Getter;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.UserDialogs;
import com.pdg.adventure.view.support.ViewHints;

public class ItemViewSupporter {

    private final AdventureService adventureService;
    private final AdventureData adventureData;
    private final LocationData locationData;
    private final ItemContainerData listedContainer;
    private final Div gridContainer;
    private final Button edit;

    @Getter
    private String targetItemId;

    public ItemViewSupporter(final AdventureService aAdventureService, final AdventureData aAdventureData,
                             final LocationData aLocationData, final ItemContainerData aListedContainer,
                             final Div aGridContainer, final Button aEdit) {
        adventureService = aAdventureService;
        adventureData = aAdventureData;
        locationData = aLocationData;
        listedContainer = aListedContainer;
        gridContainer = aGridContainer;
        edit = aEdit;
    }

    private static ConfirmDialog getConfirmDialog(final ItemData anItem) {
        return UserDialogs.getConfirmDialog("Delete Item", "item", anItem.getId());
    }

    /**
     * Asks for confirmation, then removes the item from the container it is in and saves the adventure.
     *
     * @param aAfterDelete refreshes the calling view's list once the item is gone
     */
    public void confirmDeleteItem(ItemContainerData aParent, ItemData anItem, Runnable aAfterDelete) {
        String itemId = anItem.getId();
        long held = anItem instanceof ItemContainerData holder
                ? holder.getItems().stream().filter(Objects::nonNull).count() : 0;
        if (held > 0) {
            Notification notification = Notification.show(
                    "Cannot delete item '" + itemId + "' because it still holds " + held + " thing(s).", 5000,
                    Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        // Only count usages in commands and other non-container references
        List<ItemUsageTracker.ItemUsage> blockingUsages = ItemUsageTracker.findItemUsagesExcludingLocationContainers(
                adventureData, itemId);
        int usageCount = blockingUsages.size();

        if (usageCount > 0) {
            Notification notification = Notification.show(
                    "Cannot delete item '" + itemId + "' because it is referenced in " + usageCount +
                    " command(s). Please remove those references first.", 5000, Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        } else {
            final var dialog = getConfirmDialog(anItem);

            dialog.addConfirmListener(_ -> {
                aParent.getItems().removeIf(i -> i != null && itemId.equals(i.getId()));
                adventureService.saveAdventureData(adventureData);

                aAfterDelete.run();
            });

            dialog.open();
        }
    }

    Grid<ItemData> fillGUI() {
        // Use items already loaded in memory; leave out null items (they come from an earlier builder's reference
        // that leads nowhere)
        List<ItemData> items = listedContainer == null ? List.of()
                : listedContainer.getItems().stream().filter(Objects::nonNull).toList();

        gridContainer.removeAll();
        // a new grid has no selection; without this, "Edit Item" would keep pointing at a deleted item
        targetItemId = null;
        edit.setEnabled(false);
        Grid<ItemData> grid = getItemsGrid(items);
        gridContainer.add(grid);

        return grid;
    }

    private Grid<ItemData> getItemsGrid(List<ItemData> items) {
        Grid<ItemData> grid = new Grid<>(ItemData.class, false);

        grid.addColumn(item -> item.getDescriptionData().getSafeAdjective()).setHeader(VocabularyData.ADJECTIVE_TEXT);
        grid.addColumn(item -> item.getDescriptionData().getSafeNoun()).setHeader(VocabularyData.NOUN_TEXT)
            .setSortable(true);
        grid.addColumn(DescriptionTexts::formatDescription).setHeader(VocabularyData.SHORT_TEXT).setSortable(true)
            .setAutoWidth(true);

        grid.addColumn(item -> item.isContainable() ? VocabularyData.YES_TEXT : VocabularyData.NO_TEXT)
            .setHeader(VocabularyData.CONTAINABLE_TEXT);
        grid.addColumn(item -> item.isWearable() ? VocabularyData.YES_TEXT : VocabularyData.NO_TEXT)
            .setHeader(VocabularyData.WEARABLE_TEXT);
        grid.addColumn(item -> item.isWorn() ? VocabularyData.YES_TEXT : VocabularyData.NO_TEXT)
            .setHeader(VocabularyData.WORN_TEXT);


        ViewHints.setSize(grid);
        grid.setEmptyStateText("Create some items.");

        grid.setItems(items);

        grid.addSelectionListener(selection -> {
            Optional<ItemData> optionalItem = selection.getFirstSelectedItem();
            if (optionalItem.isPresent()) {
                targetItemId = optionalItem.get().getId();
                edit.setEnabled(true);
            } else {
                edit.setEnabled(false);
            }
        });

        grid.addItemDoubleClickListener(e -> {
            targetItemId = e.getItem().getId();
            navigateToItemEditor(targetItemId);
        });

        // Add context menu
        createContextMenu(grid);

        return grid;
    }


    private void navigateToItemEditor(String anItemId) {
        UI.getCurrent().navigate(ItemEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.ITEM_ID.getValue(), anItemId),
                                                     new RouteParam(RouteIds.LOCATION_ID.getValue(),
                                                                    locationData.getId()),
                                                     new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())));
    }

    private void showItemUsage(ItemData item) {
        List<ItemUsageTracker.ItemUsage> usages = ItemUsageTracker.findItemUsages(adventureData, item.getId());
        UserDialogs.showUsages("Item Usage", "item", item.getId(), usages);
    }

    private void createContextMenu(Grid<ItemData> grid) {
        GridContextMenu<ItemData> contextMenu = grid.addContextMenu();

        contextMenu.addItem("Edit", e -> e.getItem().ifPresent(item -> navigateToItemEditor(item.getId())));

        contextMenu.addItem("Find Usage", e -> e.getItem().ifPresent(this::showItemUsage));

        contextMenu.addComponent(new Hr());

        contextMenu.addItem("Delete", e -> {
            final Optional<ItemData> item = e.getItem();
            item.ifPresent(this::confirmDeleteListedItem);
        });
    }

    // package-private for tests: a GridContextMenu click cannot be driven reliably
    void confirmDeleteListedItem(ItemData anItem) {
        confirmDeleteItem(listedContainer, anItem, this::fillGUI);
    }
}
