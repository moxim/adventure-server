package com.pdg.adventure.view.item;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.location.LocationEditorView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewHints;

@Route(value = "author/adventures/:adventureId/locations/:locationId/items", layout = ItemsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class ItemsMenuView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;
    private final Div gridContainer;
    private final Button create;
    private final Button edit;
    private transient AdventureData adventureData;
    private transient ItemContainerData listedContainer;
    private transient String locationId;
    private String pageTitle;
    private transient ItemViewSupporter itemViewSupporter;

    public ItemsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {

        setSizeFull();

        adventureService = anAdventureService;
        accessService = anAccessService;

        edit = new Button("Edit Item", _ -> UI.getCurrent().navigate(
                ItemEditorView.class, RouteIds.item(adventureId(), itemViewSupporter.getTargetItemId())));
        edit.setEnabled(false);

        create = new Button("Create Item", _ -> createItem());

        Button backButton = new Button("Back", _ -> navigateUp());
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(edit, create, backButton);
        leftSide.setMaxWidth("15%");

        gridContainer = new Div();
        gridContainer.setSizeFull();

        VerticalLayout rightSide = new VerticalLayout(ViewHints.doubleClickEditHint(), gridContainer);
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
        resolveListedContainer(resolvedAdventure.get(), event)
                .ifPresent(container -> {
                    setData(resolvedAdventure.get(), container);
                    pageTitle = titleFor(resolvedAdventure.get(), container);
                });
    }

    /** What the header says above the list: whose items these are. */
    String titleFor(AdventureData anAdventureData, ItemContainerData aContainer) {
        return "Items of Location " + DescriptionTexts.nameOf(anAdventureData.getLocationData().get(locationId));
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    /** The container whose items the view lists. Empty when the route names none, after forwarding elsewhere. */
    Optional<ItemContainerData> resolveListedContainer(AdventureData anAdventureData, BeforeEnterEvent event) {
        Optional<LocationData> location = AdventureRouteResolver.resolveLocationOrForward(anAdventureData, event);
        locationId = location.map(LocationData::getId).orElse(null);
        return location.map(LocationData::getItemContainerData);
    }

    private void createItem() {
        UI.getCurrent().navigate(ItemEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureId())),
                                 ItemEditorView.newItemIn(listedContainer, false));
    }

    void navigateUp() {
        HistoryNavigation.navigateUp(LocationEditorView.class, new RouteParameters(
                new RouteParam(RouteIds.LOCATION_ID.getValue(), locationId),
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureId())));
    }

    String adventureId() {
        return adventureData.getId();
    }

    private void setData(AdventureData anAdventureData, ItemContainerData aContainer) {
        adventureData = anAdventureData;
        listedContainer = aContainer;
        itemViewSupporter = new ItemViewSupporter(adventureService, adventureData, aContainer, gridContainer, edit);
        itemViewSupporter.fillGUI();
    }
}
