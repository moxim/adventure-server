package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import jakarta.annotation.security.RolesAllowed;

import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;

/** The editor of a location's or an item's command. */
@Route(value = "author/adventures/:adventureId/locations/:locationId/commands/:commandId/edit", layout = CommandMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/locations/:locationId/commands/new", layout = CommandMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/items/:itemId/commands/:commandId/edit", layout = CommandMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/items/:itemId/commands/new", layout = CommandMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class CommandEditorView extends AbstractCommandEditorView {

    public CommandEditorView(AdventureService anAdventureService, AdventureAccessService anAccessService) {
        super(anAdventureService, anAccessService);
    }
}
