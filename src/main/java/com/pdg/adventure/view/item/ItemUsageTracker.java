package com.pdg.adventure.view.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.action.*;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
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

        for (ActionScanner.ScannedAction scanned : ActionScanner.scan(adventureData, ActionData.class)) {
            checkItemAction(scanned, itemId, usages);
            addIfNamed(containerReference(scanned.action()), "Action #" + scanned.actionNumber(),
                       scanned.commandSpecification(), scanned.origin(), itemId, usages);
        }
        for (ActionScanner.ScannedCondition scanned : ActionScanner.scanConditions(adventureData,
                                                                                    PreConditionData.class)) {
            checkItemCondition(scanned, itemId, usages);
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
        for (ActionScanner.ScannedAction scanned : ActionScanner.scan(adventureData, ActionData.class)) {
            ItemReference reference = containerReference(scanned.action());
            if (reference != null && itemId.equals(reference.itemId())) {
                ActionScanner.Origin origin = scanned.origin();
                usages.add(new ItemUsage(reference.actionType(), origin.locationId(), origin.locationDescription(),
                                         "Action #" + scanned.actionNumber(), scanned.commandSpecification(),
                                         origin.source()));
            }
        }
        return usages;
    }

    private static ItemReference containerReference(ActionData anAction) {
        return switch (anAction) {
            case MoveItemActionData move -> new ItemReference(move.getDestinationId(), "Move Item Action");
            case ListAtActionData listAt -> new ItemReference(listAt.getContainerId(), "List At Action");
            case CreateActionData create -> new ItemReference(create.getContainerProviderId(), "Create Action");
            default -> null;
        };
    }

    /**
     * Check if an action references the target item and add to usages list if it does. The item's own commands do
     * not count: they are deleted together with it, and typically refer to it (its "take" command takes it, its
     * conditions ask whether it is here).
     */
    private static void checkItemAction(ActionScanner.ScannedAction scanned, String targetItemId,
                                        List<ItemUsage> usages) {
        ItemReference reference = switch (scanned.action()) {
            case TakeActionData take -> new ItemReference(take.getThingId(), "Take Action");
            case DropActionData drop -> new ItemReference(drop.getThingId(), "Drop Action");
            case WearActionData wear -> new ItemReference(wear.getThingId(), "Wear Action");
            case MoveItemActionData move -> new ItemReference(move.getThingId(), "Move Item Action");
            case CreateActionData create -> new ItemReference(create.getThingId(), "Create Action");
            case DestroyActionData destroy -> new ItemReference(destroy.getThingId(), "Destroy Action");
            case RemoveActionData remove -> new ItemReference(remove.getThingId(), "Remove Action");
            case LightActionData light -> new ItemReference(light.getThingId(), "Light Action");
            case DescribeActionData describe -> new ItemReference(describe.getTargetId(), "Describe Action");
            default -> null;
        };

        addIfNamed(reference, "Action #" + scanned.actionNumber(), scanned.commandSpecification(),
                   scanned.origin(), targetItemId, usages);
    }

    /** Check if a precondition (also one wrapped in a Not) names the target item. */
    private static void checkItemCondition(ActionScanner.ScannedCondition scanned, String targetItemId,
                                           List<ItemUsage> usages) {
        ItemReference reference = switch (scanned.condition()) {
            case CarriedConditionData carried -> new ItemReference(carried.getItemId(), "Carried Condition");
            case HereConditionData here -> new ItemReference(here.getThingId(), "Here Condition");
            case WornConditionData worn -> new ItemReference(worn.getThingId(), "Worn Condition");
            case ItemAtConditionData itemAt -> new ItemReference(itemAt.getThingId(), "Item At Condition");
            default -> null;
        };
        addIfNamed(reference, "Condition #" + scanned.conditionNumber(), scanned.commandSpecification(),
                   scanned.origin(), targetItemId, usages);
    }

    private static void addIfNamed(ItemReference reference, String context, String commandSpecification,
                                   ActionScanner.Origin origin, String targetItemId, List<ItemUsage> usages) {
        boolean isOwnCommand = targetItemId.equals(origin.holderItemId());
        if (!isOwnCommand && reference != null && targetItemId.equals(reference.itemId())) {
            usages.add(new ItemUsage(reference.actionType(), origin.locationId(), origin.locationDescription(),
                                     context, commandSpecification, origin.source()));
        }
    }

    private record ItemReference(String itemId, String actionType) {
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
