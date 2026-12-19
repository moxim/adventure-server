package com.pdg.adventure.view.support;

import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;

public enum RouteIds {
    ADVENTURE_ID("adventureId"),
    LOCATION_ID("locationId"),
    COMMAND_ID("commandId"),
    DIRECTION_ID("directionId"),
    MESSAGE_ID("messageId"),
    PICTURE_ID("pictureId"),
    SOUND_ID("soundId"),
    ITEM_ID("itemId"),
    SUB_WORKFLOW_ID("subWorkflowId");

    private final String routeParam;

    RouteIds(String routeParam) {
        this.routeParam = routeParam;
    }

    public String getValue() {
        return routeParam;
    }

    /** The route parameters of every view about one item: where the item is does not matter. */
    public static RouteParameters item(String anAdventureId, String anItemId) {
        return new RouteParameters(new RouteParam(ADVENTURE_ID.getValue(), anAdventureId),
                                   new RouteParam(ITEM_ID.getValue(), anItemId));
    }
}
