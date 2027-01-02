package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;

/** The editor of one of an item's orders. Unlike an item's command, it may name any noun. */
@Route(value = "author/adventures/:adventureId/items/:itemId/orders/:commandId/edit",
       layout = CommandMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/items/:itemId/orders/new",
            layout = CommandMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class OrderEditorView extends AbstractCommandEditorView {

    public OrderEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService);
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
