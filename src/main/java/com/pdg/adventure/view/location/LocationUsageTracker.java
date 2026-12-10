package com.pdg.adventure.view.location;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.view.support.ActionScanner;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.TrackedUsage;

/**
 * Utility class for tracking location usage throughout an adventure.
 * Finds the starting location, direction destinations, and the actions and preconditions that name a location (or
 * its item container) in every place a command can live (see {@link ActionScanner}).
 */
public class LocationUsageTracker {

    /**
     * Data class representing a single usage of a location.
     */
    public static class LocationUsage implements TrackedUsage {
        private String usageType;
        private final String sourceLocationId;
        private final String sourceLocationDescription;
        private final String context;
        private final String commandSpecification;
        private final String source;

        private LocationUsage() {
            // this c'tor can never be called, so it can never be instantiated, so we can assign any crap to
            // those attributes and keep the compiler happy
            this.usageType = "";
            this.sourceLocationId = "";
            this.sourceLocationDescription = "";
            this.context = "";
            this.commandSpecification = "";
            this.source = null;
        }

        public LocationUsage(String usageType, String sourceLocationId, String sourceLocationDescription,
                             String context, String commandSpecification) {
            this(usageType, sourceLocationId, sourceLocationDescription, context, commandSpecification, null);
        }

        /**
         * @param source where the command lives when that is not a location's own command list, e.g.
         *               {@code Item 'brass key'} or {@code Workflow I entry}; {@code null} for a location's own command
         */
        public LocationUsage(String usageType, String sourceLocationId, String sourceLocationDescription,
                             String context, String commandSpecification, String source) {
            this.usageType = usageType;
            this.sourceLocationId = sourceLocationId;
            this.sourceLocationDescription = sourceLocationDescription;
            this.context = context;
            this.commandSpecification = commandSpecification;
            this.source = source;
        }

        public String getUsageType() {
            return usageType;
        }

        public String getSourceLocationId() {
            return sourceLocationId;
        }

        public String getSourceLocationDescription() {
            return sourceLocationDescription;
        }

        public String getContext() {
            return context;
        }

        public String getCommandSpecification() {
            return commandSpecification;
        }

        public String getDisplayText() {
            StringBuilder sb = new StringBuilder();
            sb.append(usageType).append(": ");

            if ("Starting Location".equals(usageType)) {
                sb.append(context);
            } else if ("Direction".equals(usageType)) {
                String locationName = sourceLocationDescription != null ? sourceLocationDescription : sourceLocationId;
                sb.append("From '").append(locationName).append("' → ").append(context);
            } else {
                String locationName = sourceLocationDescription != null ? sourceLocationDescription : sourceLocationId;
                if (source == null) {
                    sb.append("From '").append(locationName).append('\'');
                } else {
                    sb.append(source);
                    if (locationName != null) {
                        sb.append(" in '").append(locationName).append('\'');
                    }
                }
                sb.append(" | Command: ").append(commandSpecification).append(" | ").append(context);
            }

            return sb.toString();
        }
    }

    /**
     * Find all usages of a specific location in an adventure. What lives in the location itself (its commands,
     * exits and items) does not count: it is deleted together with the location.
     *
     * @param adventureData The adventure to search
     * @param locationId    The location ID to find
     * @return List of LocationUsage objects describing where the location is referenced
     */
    public static List<LocationUsage> findLocationUsages(AdventureData adventureData, String locationId) {
        List<LocationUsage> usages = new ArrayList<>();

        if (adventureData == null || locationId == null || locationId.isEmpty()) {
            return usages;
        }

        // Check if this is the starting location
        if (locationId.equals(adventureData.getCurrentLocationId())) {
            usages.add(new LocationUsage(
                    "Starting Location",
                    null,
                    null,
                    "This is the starting location for the adventure",
                    null
            ));
        }

        // Actions may name the location itself or its item container, depending on the action
        Set<String> targetIds = idsOf(adventureData, locationId);

        if (adventureData.getLocationData() != null) {
            adventureData.getLocationData().forEach((sourceLocationId, location) -> {
                if (!locationId.equals(sourceLocationId)) {
                    checkDirections(location, sourceLocationId, locationId, usages);
                }
            });
        }

        for (ActionScanner.ScannedAction scanned : ActionScanner.scan(adventureData, ActionData.class)) {
            if (!locationId.equals(scanned.origin().locationId())) {
                checkAction(scanned, targetIds, usages);
            }
        }
        for (ActionScanner.ScannedCondition scanned : ActionScanner.scanConditions(adventureData,
                                                                                    PreConditionData.class)) {
            if (!locationId.equals(scanned.origin().locationId())) {
                checkCondition(scanned, locationId, usages);
            }
        }

        return usages;
    }

    private static Set<String> idsOf(AdventureData adventureData, String locationId) {
        Set<String> ids = new HashSet<>();
        ids.add(locationId);
        LocationData location = adventureData.getLocationData() == null
                                ? null : adventureData.getLocationData().get(locationId);
        if (location != null && location.getItemContainerData() != null
            && location.getItemContainerData().getId() != null) {
            ids.add(location.getItemContainerData().getId());
        }
        if (location != null) {
            // deleting the location takes along what lies in it, so also the containers that items there are
            ItemTree.under(location.getItemContainerData()).stream().map(ItemTree.Placed::item)
                    .filter(ItemContainerData.class::isInstance).forEach(holder -> ids.add(holder.getId()));
        }
        return ids;
    }

    /**
     * Check if any direction of the source location leads to the target location.
     */
    private static void checkDirections(LocationData sourceLocation, String sourceLocationId, String targetLocationId,
                                        List<LocationUsage> usages) {
        Set<DirectionData> directions = sourceLocation == null ? null : sourceLocation.getDirectionsData();
        if (directions == null) {
            return;
        }
        String sourceLocationDesc = sourceLocation.getDescriptionData() != null ?
                                    sourceLocation.getDescriptionData().getShortDescription() : null;
        for (DirectionData direction : directions) {
            if (targetLocationId.equals(direction.getDestinationId())) {
                String directionName = direction.getDescriptionData() != null
                                       && direction.getDescriptionData().getShortDescription() != null
                                       && !direction.getDescriptionData().getShortDescription().isEmpty()
                                       ? direction.getDescriptionData().getShortDescription() : "Unknown direction";
                usages.add(new LocationUsage(
                        "Direction",
                        sourceLocationId,
                        sourceLocationDesc,
                        "Direction '" + directionName + "'",
                        null
                ));
            }
        }
    }

    /**
     * Check if an action names the target location (a Move Player) or its item container (Move Item, List At,
     * Create) and add to usages list if it does.
     */
    private static void checkAction(ActionScanner.ScannedAction scanned, Set<String> targetIds,
                                    List<LocationUsage> usages) {
        String usageType = switch (scanned.action()) {
            case MovePlayerActionData move when targetIds.contains(move.getLocationId()) -> "Move Action";
            case MoveItemActionData move when targetIds.contains(move.getDestinationId()) -> "Move Item Action";
            case ListAtActionData listAt when targetIds.contains(listAt.getContainerId()) -> "List At Action";
            case CreateActionData create when targetIds.contains(create.getContainerProviderId()) -> "Create Action";
            default -> null;
        };
        if (usageType != null) {
            ActionScanner.Origin origin = scanned.origin();
            usages.add(new LocationUsage(usageType, origin.locationId(), origin.locationDescription(),
                                         "Action #" + scanned.actionNumber(), scanned.commandSpecification(),
                                         origin.source()));
        }
    }

    /** Check if a precondition (also one wrapped in a Not) names the target location. */
    private static void checkCondition(ActionScanner.ScannedCondition scanned, String targetLocationId,
                                       List<LocationUsage> usages) {
        String usageType = switch (scanned.condition()) {
            case PlayerAtConditionData playerAt when targetLocationId.equals(playerAt.getLocationId()) ->
                    "Player At Condition";
            case ItemAtConditionData itemAt when targetLocationId.equals(itemAt.getLocationId()) ->
                    "Item At Condition";
            default -> null;
        };
        if (usageType != null) {
            ActionScanner.Origin origin = scanned.origin();
            usages.add(new LocationUsage(usageType, origin.locationId(), origin.locationDescription(),
                                         "Condition #" + scanned.conditionNumber(), scanned.commandSpecification(),
                                         origin.source()));
        }
    }

    /**
     * Count how many times a location is referenced in an adventure.
     *
     * @param adventureData The adventure to search
     * @param locationId    The location ID to count
     * @return Number of times the location is referenced
     */
    public static int countLocationUsages(AdventureData adventureData, String locationId) {
        return findLocationUsages(adventureData, locationId).size();
    }

    /**
     * Check if a location is referenced anywhere in the adventure.
     *
     * @param adventureData The adventure to search
     * @param locationId    The location ID to check
     * @return true if the location is referenced at least once
     */
    public static boolean isLocationUsed(AdventureData adventureData, String locationId) {
        return countLocationUsages(adventureData, locationId) > 0;
    }
}
