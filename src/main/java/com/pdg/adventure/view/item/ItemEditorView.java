package com.pdg.adventure.view.item;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;

/** The editor of an existing item, wherever it is, and of a new item lying in a location. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/edit", layout = ItemsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/items/new", layout = ItemsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class ItemEditorView extends AbstractItemEditorView {

    public ItemEditorView(AdventureService anAdventureService, ItemService anItemService,
                          AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
    }
}
