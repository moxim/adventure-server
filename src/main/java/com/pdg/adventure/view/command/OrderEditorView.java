package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.location.LocationsMainLayout;

/** The editor of one of an item's orders. Unlike an item's command, it may name any noun. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/orders/:commandId/edit",
       layout = LocationsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/orders/new",
            layout = LocationsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class OrderEditorView extends AbstractCommandEditorView {

    public OrderEditorView(AdventureService anAdventureService, ItemService anItemService,
                           AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
    }

    @Override
    protected CommandProviderData tableOf(ItemData anItem) {
        return anItem.getOrdersData();
    }

    @Override
    protected Class<? extends AbstractCommandsMenuView> listView() {
        return OrdersMenuView.class;
    }

    @Override
    protected String entryName() {
        return "Order";
    }

    @Override
    protected boolean fixesTriggerToItem() {
        return false;
    }
}
