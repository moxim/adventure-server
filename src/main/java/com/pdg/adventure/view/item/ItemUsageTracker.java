package com.pdg.adventure.view.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.reference.Reference;
import com.pdg.adventure.view.support.ActionScanner;
import com.pdg.adventure.view.support.ItemTree;
import com.pdg.adventure.view.support.TrackedUsage;

/**
 * Utility class for tracking item usage throughout an adventure.
 * Scans every place a command can live (see {@link ActionScanner}) for actions and preconditions that name a specific item.
 */
public class ItemUsageTracker {
    public static final String LOCATION_ITEM_TEXT = "Location Item";

    /**
     * Data class representing a single usage of an item.
     */
    public static class ItemUsage implements TrackedUsage {
        private final String usageType;
        private final String sourceLocationId;
        private final String sourceLocationDescription;
        private final String context;
        private final String commandSpecification;
        private final String source;

        ItemUsage(String usageType, String sourceLocationId, String sourceLocationDescription,
                  String context, String commandSpecification) {
            this(usageType, sourceLocationId, sourceLocationDescription, context, commandSpecification, null);
        }

        /**
         * @param source where the command lives when that is not a location's own command list, e.g.
         *               {@code Item 'brass key'} or {@code Workflow I entry}; {@code null} for a location's own command
         */
        ItemUsage(String usageType, String sourceLocationId, String sourceLocationDescription,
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

            if (LOCATION_ITEM_TEXT.equals(usageType)) {
                sb.append("In location '")
                  .append(sourceLocationDescription != null ? sourceLocationDescription : sourceLocationId).append("'");
            } else {
                String locationName = sourceLocationDescription != null ? sourceLocationDescription : sourceLocationId;
                if (source == null) {
                    sb.append("In '").append(locationName).append('\'');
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
     * Find all usages of a specific item in an adventure.
     *
     * @param adventureData The adventure to search
     * @param itemId        The item ID to find
     * @return List of ItemUsage objects describing where the item is referenced
     */
    public static List<ItemUsage> findItemUsages(AdventureData adventureData, String itemId) {
        List<ItemUsage> usages = new ArrayList<>();

        if (adventureData == null || itemId == null || itemId.isEmpty()) {
            return usages;
        }

        // Scan through all locations
        Map<String, LocationData> locations = adventureData.getLocationData();
        if (locations != null) {
            for (Map.Entry<String, LocationData> locationEntry : locations.entrySet()) {
                scanSingleLocationForItemUsage(itemId, locationEntry, usages);
            }
        }

        // The item's own commands do not count: they are deleted together with it, and typically refer to it (its
        // "take" command takes it, its conditions ask whether it is here).
        for (ActionScanner.ScannedReference scanned : ActionScanner.scanReferences(adventureData)) {
            boolean isOwnCommand = itemId.equals(scanned.origin().holderItemId());
            if (!isOwnCommand && (scanned.is(Reference.Kind.ITEM, itemId) || isContainerAction(scanned, itemId))) {
                usages.add(usageOf(scanned));
            }
        }

        return usages;
    }

    private static void scanSingleLocationForItemUsage(final String itemId,
                                                       final Map.Entry<String, LocationData> locationEntry,
                                                       final List<ItemUsage> usages) {
        LocationData location = locationEntry.getValue();
        String sourceLocationId = locationEntry.getKey();
        String sourceLocationDesc = location.getDescriptionData() != null ?
                                    location.getDescriptionData().getShortDescription() : null;

        // Check if item is in this location, lying there or held by something that does
        if (ItemTree.find(location.getItemContainerData(), itemId).isPresent()) {
            usages.add(new ItemUsage(
                    LOCATION_ITEM_TEXT,
                    sourceLocationId,
                    sourceLocationDesc,
                    "Item is in this location",
                    null
            ));
        }
    }

    /**
     * Find the actions that put something into an item that holds things, or list what it holds. Unlike
     * {@link #findItemUsages} this includes the item's own commands: they stay when it stops holding things.
     *
     * @param adventureData The adventure to search
     * @param itemId        The id of the item that holds things
     * @return List of ItemUsage objects naming the item as a container
     */
    public static List<ItemUsage> findContentsUsages(AdventureData adventureData, String itemId) {
        List<ItemUsage> usages = new ArrayList<>();
        if (adventureData == null || itemId == null || itemId.isEmpty()) {
            return usages;
        }
        for (ActionScanner.ScannedReference scanned : ActionScanner.scanReferences(adventureData)) {
            if (isContainerAction(scanned, itemId)) {
                usages.add(usageOf(scanned));
            }
        }
        return usages;
    }

    /** An action that puts something into the item, or lists what it holds (Move Item, Create, List At). */
    private static boolean isContainerAction(ActionScanner.ScannedReference scanned, String itemId) {
        return !scanned.fromCondition() && scanned.is(Reference.Kind.CONTAINER, itemId);
    }

    private static ItemUsage usageOf(ActionScanner.ScannedReference scanned) {
        ActionScanner.Origin origin = scanned.origin();
        return new ItemUsage(scanned.usageLabel(), origin.locationId(), origin.locationDescription(),
                             scanned.context(), scanned.commandSpecification(), origin.source());
    }

    /**
     * Count how many times an item is referenced in an adventure.
     *
     * @param adventureData The adventure to search
     * @param itemId        The item ID to count
     * @return Number of times the item is referenced
     */
    public static int countItemUsages(AdventureData adventureData, String itemId) {
        return findItemUsages(adventureData, itemId).size();
    }

    /**
     * Find all non-location-container usages of an item (e.g., command actions).
     * This is useful for showing users what references prevent an item from being deleted.
     *
     * @param adventureData The adventure to search
     * @param itemId        The item ID to find
     * @return List of ItemUsage objects excluding location container references
     */
    public static List<ItemUsage> findItemUsagesExcludingLocationContainers(AdventureData adventureData,
                                                                            String itemId) {
        List<ItemUsage> allUsages = findItemUsages(adventureData, itemId);
        return allUsages.stream()
                        .filter(usage -> !LOCATION_ITEM_TEXT.equals(usage.getUsageType()))
                        .toList();
    }

    /**
     * Check if an item is referenced anywhere in the adventure.
     *
     * @param adventureData The adventure to search
     * @param itemId        The item ID to check
     * @return true if the item is referenced at least once
     */
    public static boolean isItemUsed(AdventureData adventureData, String itemId) {
        return countItemUsages(adventureData, itemId) > 0;
    }
}
