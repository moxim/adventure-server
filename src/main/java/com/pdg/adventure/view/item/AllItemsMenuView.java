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

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.pdg.adventure.model.*;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.component.EntityList;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.GridProvider;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewHints;

/**
 * Every item of an adventure, wherever it starts: in a location, in another item, in the player's pocket or not placed.
 * New items can be created in any of these places.
 */
@Route(value = "author/adventures/:adventureId/items", layout = ItemsMainLayout.class)
@PageTitle("All Items")
@RolesAllowed("ROLE_AUTHOR")
public class AllItemsMenuView extends VerticalLayout implements BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final EntityList<ItemRow> list;
    private final ComboBox<ItemPlacement.Place> placeSelector;
    private final Span numberOfItems;
    private transient ItemViewSupporter itemViewSupporter;
    private transient AdventureData adventureData;

    public AllItemsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;

        numberOfItems = new Span();

        placeSelector = new ComboBox<>("Create in");
        placeSelector.setItemLabelGenerator(ItemPlacement.Place::label);
        placeSelector.setTooltipText("Select where the new item starts; a Create action can bring one that is not "
                                     + "placed into the game");
        placeSelector.setWidthFull();
        placeSelector.addValueChangeListener(event -> {
            if (event.getValue() == null) {
                selectPlace(null);
            }
        });

        // Create item button
        Button createButton = new Button("Create Item", _ -> navigateToCreateItem(placeSelector.getValue().container()));
        createButton.setIcon(new Icon(VaadinIcon.PLUS));

        Button backButton = new Button("Back",
                                       _ -> HistoryNavigation.navigateUp(AdventureEditorView.class, new RouteParameters(
                                               new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                              adventureData.getId()))));
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(numberOfItems, placeSelector, createButton, backButton);
        leftSide.setMaxWidth("20%");

        list = new EntityList<>(createGrid(), "Find item", "Find items by ID, noun, adjective, or description",
                                (adapter, term) -> contains(adapter.getId(), term)
                                                   || contains(adapter.getAdjective(), term)
                                                   || contains(adapter.getNoun(), term)
                                                   || contains(adapter.getShortDescription(), term)
                                                   || contains(adapter.getStartsIn(), term));
        list.onOpen("Edit", adapter -> navigateToItemEditor(adapter.getId()));
        list.usages("item", DescriptionTexts::nameOf,
                    adapter -> ItemUsageTracker.findItemUsages(adventureData, adapter.getId()));
        list.addAction("Move to…", this::openMoveDialog);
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

    private void navigateToCreateItem(ItemContainerData aContainer) {
        boolean unplaced = aContainer == adventureData.getUnplacedItems();
        UI.getCurrent().navigate(ItemEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())),
                                 ItemEditorView.newItemIn(unplaced ? null : aContainer, true));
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

        // only its delete is used here, so it gets no container to list, and stand-ins for the components
        itemViewSupporter = new ItemViewSupporter(adventureService, adventureData, null, new Div(), new Button());

        fillGUI();
    }

    private void fillGUI() {
        List<ItemPlacement.Place> places = ItemPlacement.places(adventureData);
        Map<String, String> labels = new HashMap<>();
        places.forEach(place -> labels.put(place.container().getId(), place.label()));
        List<ItemRow> rows = ItemTree.all(adventureData).stream()
                                     .map(placed -> new ItemRow(placed, labels.get(placed.parent().getId()))).toList();
        numberOfItems.setText("Total Items: " + rows.size());
        list.setItems(rows);

        ItemPlacement.Place chosen = placeSelector.getValue();
        placeSelector.setItems(places);
        selectPlace(chosen);
    }

    /**
     * Selects the place if it still exists, otherwise Not placed, which is always the first. The label does not
     * count: that of a holder changes when it is moved.
     */
    private void selectPlace(ItemPlacement.Place aPlaceOrNull) {
        List<ItemPlacement.Place> places = placeSelector.getListDataView().getItems().toList();
        if (!places.isEmpty()) {
            placeSelector.setValue(places.stream()
                                         .filter(place -> aPlaceOrNull != null
                                                          && place.container().equals(aPlaceOrNull.container()))
                                         .findFirst().orElseGet(places::getFirst));
        }
    }

    private Grid<ItemRow> createGrid() {
        GridProvider<ItemRow> gridProvider = new GridProvider<>(ItemRow.class);
        gridProvider.hideIdColumn();
        gridProvider.addColumn(ItemRow::getAdjective, VocabularyData.ADJECTIVE_TEXT);
        gridProvider.addColumn(ItemRow::getNoun, VocabularyData.NOUN_TEXT);
        gridProvider.addColumn(ItemRow::getStartsIn, "Starts in");
        gridProvider.addColumn(ItemRow::getContainable, VocabularyData.CONTAINABLE_TEXT);
        gridProvider.addColumn(ItemRow::getWearable, VocabularyData.WEARABLE_TEXT);
        gridProvider.addColumn(ItemRow::getWorn, VocabularyData.WORN_TEXT);

        Grid<ItemRow> grid = gridProvider.getGrid();
        ViewHints.setSize(grid);
        grid.setEmptyStateText("Create some items.");
        return grid;
    }

    private void navigateToItemEditor(String itemId) {
        UI.getCurrent().navigate(ItemEditorView.class, RouteIds.item(adventureData.getId(), itemId),
                                 ItemEditorView.openedFromAllItems());
    }

    // package-private for tests, as confirmDeleteItem
    void openMoveDialog(ItemRow aRow) {
        new MoveItemDialog(adventureData, aRow.getPlaced(), () -> adventureService.saveAdventureData(adventureData),
                           this::fillGUI).open();
    }

    // package-private for tests: a GridContextMenu click cannot be driven reliably
    void confirmDeleteItem(ItemRow adapter) {
        ItemTree.Placed placed = adapter.getPlaced();
        itemViewSupporter.confirmDeleteItem(placed.parent(), placed.item(), this::fillGUI);
    }

    // package-private for tests
    EntityList<ItemRow> list() {
        return list;
    }
}
