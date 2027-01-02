package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;

/** The commands of a location, or of an item. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/commands", layout = CommandMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/items/:itemId/commands", layout = CommandMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class CommandsMenuView extends AbstractCommandsMenuView {

    public CommandsMenuView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService);
    }
}
