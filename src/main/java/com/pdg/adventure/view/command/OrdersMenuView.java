package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.adventure.AdventuresMainLayout;

/** The orders of an item: what it does when told to. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/orders",
       layout = AdventuresMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class OrdersMenuView extends AbstractCommandsMenuView {

    public OrdersMenuView(AdventureService anAdventureService, ItemService anItemService,
                          AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
    }

    @Override
    protected CommandProviderData tableOf(ItemData anItem) {
        return anItem.getOrdersData();
    }

    @Override
    protected Class<? extends AbstractCommandEditorView> editorView() {
        return OrderEditorView.class;
    }

    @Override
    protected String titlePrefix() {
        return "Orders for ";
    }
}
