package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.ItemService;
import com.pdg.adventure.view.adventure.AdventuresMainLayout;

/** The commands of a location, or of an item. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/commands", layout = AdventuresMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/items/:itemId/commands", layout = AdventuresMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class CommandsMenuView extends AbstractCommandsMenuView {

    public CommandsMenuView(AdventureService anAdventureService, ItemService anItemService,
                            AdventureAccessService anAccessService) {
        super(anAdventureService, anItemService, anAccessService);
    }
}
