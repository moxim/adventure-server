package com.pdg.adventure.view.support;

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
}
