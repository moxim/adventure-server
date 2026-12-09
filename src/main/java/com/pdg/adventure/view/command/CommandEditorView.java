package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.location.LocationsMainLayout;

/** The editor of a location's or an item's command. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/commands/:commandId/edit", layout = LocationsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/commands/new", layout = LocationsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/commands/:commandId/edit", layout = LocationsMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/commands/new", layout = LocationsMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class CommandEditorView extends AbstractCommandEditorView {

    public CommandEditorView(AdventureService anAdventureService, ItemService anItemService,
                             AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
    }
}
