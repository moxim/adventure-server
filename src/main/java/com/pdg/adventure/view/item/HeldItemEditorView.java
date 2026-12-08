package com.pdg.adventure.view.item;

import com.vaadin.flow.router.BeforeEnterEvent;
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
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;

/**
 * The editor for a new item inside another one. Here {@code :itemId} names the holder, not the new item; once saved,
 * the item is edited like any other.
 */
@Route(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/contents/new",
       layout = ItemsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class HeldItemEditorView extends AbstractItemEditorView {

    public HeldItemEditorView(AdventureService anAdventureService, ItemService anItemService,
                              AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
    }

    @Override
    Optional<String> editedItemId(BeforeEnterEvent event) {
        return Optional.empty();
    }

    @Override
    Optional<ItemContainerData> containerForNewItem(AdventureData anAdventureData, LocationData aLocationData,
                                                    BeforeEnterEvent event) {
        Optional<ItemData> item = AdventureRouteResolver.resolveItemOrForward(anAdventureData, aLocationData, event);
        if (item.isEmpty()) {
            return Optional.empty();
        }
        if (item.get() instanceof ItemContainerData holder) {
            return Optional.of(holder);
        }
        event.forwardTo(ItemsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureData.getId()),
                new RouteParam(RouteIds.LOCATION_ID.getValue(), aLocationData.getId())));
        return Optional.empty();
    }
}
