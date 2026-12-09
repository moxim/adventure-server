package com.pdg.adventure.view.item;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.location.LocationEditorView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewSupporter;

@Route(value = "author/adventures/:adventureId/locations/:locationId/items", layout = ItemsMainLayout.class)
@PageTitle("Items")
@RolesAllowed("ROLE_AUTHOR")
public class ItemsMenuView extends VerticalLayout implements BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final Div gridContainer;
    private final Button create;
    private final Button edit;
    final Button backButton;
    private transient AdventureData adventureData;
    private transient LocationData locationData;
    private transient ItemViewSupporter itemViewSupporter;
    private transient String selectedItemId;

    public ItemsMenuView(AdventureService anAdventureService, ItemService anItemService,
                         AdventureAccessService anAccessService) {

        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;

        edit = new Button("Edit Item", _ -> {
            UI.getCurrent().navigate(ItemEditorView.class,
                                     new RouteParameters(new RouteParam(RouteIds.ITEM_ID.getValue(),
                                                                        itemViewSupporter.getTargetItemId()),
                                                         new RouteParam(RouteIds.LOCATION_ID.getValue(),
                                                                        locationData.getId()),
                                                         new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                        adventureData.getId())));
        });
        edit.setEnabled(false);

        create = new Button("Create Item", _ -> createItem());

        backButton = new Button("Back to Location", _ -> navigateUp());
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(edit, create, backButton);
        leftSide.setMaxWidth("15%");

        gridContainer = new Div();
        gridContainer.setSizeFull();

        VerticalLayout rightSide = new VerticalLayout(ViewSupporter.doubleClickEditHint(), gridContainer);
        rightSide.setSizeFull();

        HorizontalLayout jumpRow = new HorizontalLayout(leftSide, rightSide);
        jumpRow.setSizeFull();

        setMargin(true);
        setPadding(true);

        add(jumpRow);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        Optional<LocationData> resolvedLocation = AdventureRouteResolver.resolveLocationOrForward(resolvedAdventure.get(), event);
        if (resolvedLocation.isEmpty()) {
            return;
        }
        resolveListedContainer(resolvedAdventure.get(), resolvedLocation.get(), event)
                .ifPresent(container -> setData(resolvedAdventure.get(), resolvedLocation.get(), container));
    }

    /** The container whose items the view lists. Empty when the route names none, after forwarding elsewhere. */
    Optional<ItemContainerData> resolveListedContainer(AdventureData anAdventureData, LocationData aLocationData,
                                                       BeforeEnterEvent event) {
        selectedItemId = event.getRouteParameters().get(RouteIds.ITEM_ID.getValue()).orElse(null);
        return Optional.of(aLocationData.getItemContainerData());
    }

    void createItem() {
        UI.getCurrent().navigate(ItemEditorView.class, locationRoute());
    }

    void navigateUp() {
        HistoryNavigation.navigateUp(LocationEditorView.class, locationRoute());
    }

    /** The route parameters naming the adventure and location the view is showing. */
    RouteParameters locationRoute() {
        return new RouteParameters(new RouteParam(RouteIds.LOCATION_ID.getValue(), locationData.getId()),
                                   new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()));
    }

    private void setData(AdventureData anAdventureData, LocationData aLocationData, ItemContainerData aContainer) {
        adventureData = anAdventureData;
        locationData = aLocationData;
        itemViewSupporter = new ItemViewSupporter(adventureService, adventureData, locationData, aContainer,
                                                  gridContainer, edit);
        final Grid<ItemData> itemDataGrid = itemViewSupporter.fillGUI();
        if (selectedItemId != null) {
            itemDataGrid.select(itemDataGrid.getDataProvider()
                                          .fetch(new com.vaadin.flow.data.provider.Query<>())
                                          .filter(itemData -> itemData.getId().equals(selectedItemId))
                                          .findFirst()
                                          .orElse(null));
        }
    }
}
