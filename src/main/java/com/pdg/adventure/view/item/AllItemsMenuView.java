package com.pdg.adventure.view.item;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.pdg.adventure.model.*;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.component.EntityList;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.GridProvider;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.ViewHints;

/**
 * View that shows all items across all locations in an adventure.
 * This provides an adventure-level view of items, similar to how LocationsMenuView shows all locations.
 */
@Route(value = "author/adventures/:adventureId/items", layout = ItemsMainLayout.class)
@PageTitle("All Items")
@RolesAllowed("ROLE_AUTHOR")
public class AllItemsMenuView extends VerticalLayout implements BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EntityList<ItemLocationPairAdapter> list;
    private final Button createButton;
    private final ComboBox<LocationData> locationSelector;
    private final Span numberOfItems;
    private transient ItemViewSupporter itemViewSupporter;
    private transient AdventureData adventureData;

    public AllItemsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;

        numberOfItems = new Span();

        // Location selector for creating new items
        locationSelector = new ComboBox<>("Create in Location");
        locationSelector.setItemLabelGenerator(DescriptionTexts::formatDescription);
        locationSelector.setPlaceholder("Select location");
        locationSelector.setTooltipText("Select which location to create the new item in");
        locationSelector.setWidth("50%");

        // Create item button
        createButton = new Button("Create Item", _ -> {
            LocationData selectedLocation = locationSelector.getValue();
            if (selectedLocation != null) {
                navigateToCreateItem(selectedLocation.getId());
            }
        });
        createButton.setIcon(new Icon(VaadinIcon.PLUS));
        createButton.setEnabled(false);
        locationSelector.addValueChangeListener(
                event -> createButton.setEnabled(event.getValue() != null));

        Button backButton = new Button("Back",
                                       _ -> HistoryNavigation.navigateUp(AdventureEditorView.class, new RouteParameters(
                                               new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                              adventureData.getId()))));
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(numberOfItems, locationSelector, createButton, backButton);
        leftSide.setMaxWidth("20%");

        list = new EntityList<>(createGrid(), "Find item", "Find items by ID, noun, adjective, or description",
                                (adapter, term) -> contains(adapter.getId(), term)
                                                   || contains(adapter.getAdjective(), term)
                                                   || contains(adapter.getNoun(), term)
                                                   || contains(adapter.getShortDescription(), term)
                                                   || contains(adapter.getLocationDescription(), term));
        list.onOpen("Edit", adapter -> {
            ItemLocationPair pair = adapter.getPair();
            navigateToItemEditor(pair.item().getId(), pair.location().getId());
        });
        list.usages("item", adapter -> adapter.getPair().item().getId(),
                    adapter -> ItemUsageTracker.findItemUsages(adventureData, adapter.getPair().item().getId()));
        list.contextMenu().addComponent(new Hr());
        // Not onDelete: an item's own rule decides (what it holds, and only commands count as uses).
        list.addAction("Delete", this::confirmDeleteItem);

        Div searchFieldContainer = new Div();
        searchFieldContainer.setWidthFull();
        searchFieldContainer.add(list.searchField());

        VerticalLayout rightSide = new VerticalLayout(searchFieldContainer, ViewHints.doubleClickEditHint(),
                                                      list.grid());
        rightSide.setSizeFull();

        HorizontalLayout mainRow = new HorizontalLayout(leftSide, rightSide);
        mainRow.setSizeFull();

        setMargin(true);
        setPadding(true);

        add(mainRow);
    }


    private static boolean contains(String aValue, String aTerm) {
        return aValue.toLowerCase(Locale.ROOT).contains(aTerm);
    }

    private void navigateToCreateItem(String locationId) {
        UI.getCurrent().navigate(ItemEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.LOCATION_ID.getValue(), locationId),
                                                     new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())),
                                 ItemEditorView.openedFromAllItems());
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        setData(resolvedAdventure.get());
    }

    private void setData(AdventureData anAdventureData) {
        adventureData = anAdventureData;

        // Populate location selector with all locations
        List<LocationData> locations = new ArrayList<>(adventureData.getLocationData().values());
        locationSelector.setItems(locations);

        LocationData locationData = new LocationData(); // Dummy, not used in this view
        Button edit = new Button(); // Dummy, not used in this view
        itemViewSupporter = new ItemViewSupporter(adventureService, adventureData, locationData,
                                                  locationData.getItemContainerData(), new Div(), edit);

        fillGUI();
    }

    private void fillGUI() {
        final var itemPairs = AdventureContents.getItemLocationPairs(adventureData.getLocationData().values());
        numberOfItems.setText("Total Items: " + itemPairs.size());
        list.setItems(itemPairs.stream().map(ItemLocationPairAdapter::new).toList());
    }

    private Grid<ItemLocationPairAdapter> createGrid() {
        GridProvider<ItemLocationPairAdapter> gridProvider = new GridProvider<>(ItemLocationPairAdapter.class);
        gridProvider.hideIdColumn();
        gridProvider.addColumn(ItemLocationPairAdapter::getAdjective, VocabularyData.ADJECTIVE_TEXT);
        gridProvider.addColumn(ItemLocationPairAdapter::getNoun, VocabularyData.NOUN_TEXT);
        gridProvider.addColumn(ItemLocationPairAdapter::getLocationDescription, "Location");
        gridProvider.addColumn(ItemLocationPairAdapter::getContainable, VocabularyData.CONTAINABLE_TEXT);
        gridProvider.addColumn(ItemLocationPairAdapter::getWearable, VocabularyData.WEARABLE_TEXT);
        gridProvider.addColumn(ItemLocationPairAdapter::getWorn, VocabularyData.WORN_TEXT);

        Grid<ItemLocationPairAdapter> grid = gridProvider.getGrid();
        ViewHints.setSize(grid);
        grid.setEmptyStateText("Create some items.");
        return grid;
    }

    private void navigateToItemEditor(String itemId, String locationId) {
        UI.getCurrent().navigate(ItemEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.ITEM_ID.getValue(), itemId),
                                                     new RouteParam(RouteIds.LOCATION_ID.getValue(), locationId),
                                                     new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())),
                                 ItemEditorView.openedFromAllItems());
    }

    // package-private for tests: a GridContextMenu click cannot be driven reliably
    void confirmDeleteItem(ItemLocationPairAdapter adapter) {
        ItemData item = adapter.getPair().item();
        ItemTree.find(adapter.getPair().location().getItemContainerData(), item.getId())
                .ifPresent(placed -> itemViewSupporter.confirmDeleteItem(placed.parent(), item, this::fillGUI));
    }
}
