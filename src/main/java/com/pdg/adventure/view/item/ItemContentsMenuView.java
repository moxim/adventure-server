package com.pdg.adventure.view.item;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.security.RolesAllowed;

import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;

/** The items that one item holds. Here {@code :itemId} names the holder. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/contents",
       layout = ItemsMainLayout.class)
@PageTitle("Contents")
@RolesAllowed("ROLE_AUTHOR")
public class ItemContentsMenuView extends ItemsMenuView {

    private transient String holderId;

    public ItemContentsMenuView(AdventureService anAdventureService, ItemService anItemService,
                                AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
        backButton.setText("Back to Item");
    }

    @Override
    Optional<ItemContainerData> resolveListedContainer(AdventureData anAdventureData, LocationData aLocationData,
                                                       BeforeEnterEvent event) {
        Optional<ItemData> item = AdventureRouteResolver.resolveItemOrForward(anAdventureData, aLocationData, event);
        if (item.isEmpty()) {
            return Optional.empty();
        }
        if (item.get() instanceof ItemContainerData holder) {
            holderId = holder.getId();
            return Optional.of(holder);
        }
        event.forwardTo(ItemsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureData.getId()),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), aLocationData.getId())));
        return Optional.empty();
    }

    @Override
    void createItem() {
        UI.getCurrent().navigate(HeldItemEditorView.class, holderRoute());
    }

    @Override
    void navigateUp() {
        HistoryNavigation.navigateUp(ItemEditorView.class, holderRoute());
    }

    private RouteParameters holderRoute() {
        RouteParameters location = locationRoute();
        return new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                               location.get(RouteIds.ADVENTURE_ID.getValue()).orElseThrow()),
                new RouteParam(RouteIds.LOCATION_ID.getValue(),
                               location.get(RouteIds.LOCATION_ID.getValue()).orElseThrow()),
                new RouteParam(RouteIds.ITEM_ID.getValue(), holderId));
    }
}
