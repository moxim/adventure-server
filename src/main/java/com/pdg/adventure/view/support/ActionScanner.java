package com.pdg.adventure.view.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.WorkflowData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.model.reference.Reference;
import com.pdg.adventure.view.command.action.ActionEditorRegistry;
import com.pdg.adventure.view.command.condition.ConditionEditorRegistry;

/**
 * Finds every action and every precondition of an adventure together with where it lives. A command can live in eight
 * places: a location's own commands, its directions, items lying in a location (including items nested
 * in containers), items carried in the player's pocket, items that are not placed, the three workflow lists and the
 * sub-workflow tables. The usage trackers (a message or picture "is used where?") share this one
 * traversal so none of them misses a place.
 */
public final class ActionScanner {

    private ActionScanner() {
    }

    /**
     * Where the command holding an action lives.
     *
     * @param source              what holds the command when that is not a location's own command list, e.g.
     *                            {@code Item 'brass key'} or {@code Workflow I entry}; {@code null} for a
     *                            location's own command
     * @param locationId          the location the command belongs to or lies in; {@code null} when it has none
     * @param locationDescription that location's short description; may be {@code null}
     * @param holderItemId        the id of the item that owns the command; {@code null} when no item owns it
     * @param subWorkflowId       the id of the sub-workflow whose entry the command is; {@code null} otherwise
     */
    public record Origin(String source, String locationId, String locationDescription, String holderItemId,
                         String subWorkflowId) {

        /** A command outside the sub-workflows. */
        public Origin(String source, String locationId, String locationDescription, String holderItemId) {
            this(source, locationId, locationDescription, holderItemId, null);
        }

        /** A command that no item owns. */
        public Origin(String source, String locationId, String locationDescription) {
            this(source, locationId, locationDescription, null);
        }
    }

    /**
     * One action found in an adventure.
     *
     * @param actionNumber         the action's 1-based position in its command
     * @param commandSpecification the trigger of the command (of the first command, for a command chain)
     */
    public record ScannedAction(ActionData action, int actionNumber, String commandSpecification, Origin origin) {
    }

    /**
     * One precondition found in an adventure. A condition wrapped in a Not is found as well, with the number of
     * the outermost condition.
     *
     * @param conditionNumber      the condition's 1-based position in its command's preconditions
     * @param commandSpecification the trigger of the command (of the first command, for a command chain)
     */
    public record ScannedCondition(PreConditionData condition, int conditionNumber, String commandSpecification,
                                   Origin origin) {
    }

    /**
     * One command found in an adventure.
     *
     * @param commandSpecification the trigger of the command (of the first command, for a command chain)
     */
    public record ScannedCommand(CommandData command, String commandSpecification, Origin origin) {
    }

    /**
     * One thing an action or condition points at (see {@link Reference}), found in an adventure.
     *
     * @param usageLabel           how the "used where?" panels name the action or condition, e.g. {@code Take Action}
     * @param number               the 1-based position of the action in its command, or of the (outermost) condition
     *                             in its command's preconditions
     * @param commandSpecification the trigger of the command (of the first command, for a command chain)
     * @param fromCondition        whether a condition holds the reference, rather than an action
     */
    public record ScannedReference(Reference reference, String usageLabel, int number, String commandSpecification,
                                   Origin origin, boolean fromCondition) {

        /** {@code Action #2} or {@code Condition #1}. */
        public String context() {
            return (fromCondition ? "Condition #" : "Action #") + number;
        }

        public boolean is(Reference.Kind aKind, String aKey) {
            return reference.kind() == aKind && reference.key().equals(aKey);
        }
    }

    /** Receives every command of an adventure, with its trigger text and where it lives. */
    private interface CommandVisitor {
        void visit(CommandData command, String commandSpec, Origin origin);
    }

    /**
     * All actions of the given type in the adventure.
     *
     * @return the actions found, empty when the adventure is {@code null}
     */
    public static <T extends ActionData> List<ScannedAction> scan(AdventureData adventureData, Class<T> actionType) {
        List<ScannedAction> found = new ArrayList<>();
        walk(adventureData, (command, commandSpec, origin) -> {
            if (command.getActions() == null) {
                return;
            }
            int actionNumber = 1;
            for (ActionData action : command.getActions()) {
                if (actionType.isInstance(action)) {
                    found.add(new ScannedAction(action, actionNumber, commandSpec, origin));
                }
                actionNumber++;
            }
        });
        return found;
    }

    /**
     * Everything the actions and conditions of the adventure point at: first the references of all actions, then those
     * of all conditions, each in the order the commands are found. A Not is not listed itself; the condition it wraps
     * is, with the Not's number.
     *
     * @return the references found, empty when the adventure is {@code null}
     */
    public static List<ScannedReference> scanReferences(AdventureData adventureData) {
        List<ScannedReference> found = new ArrayList<>();
        for (ScannedAction scanned : scan(adventureData, ActionData.class)) {
            String label = ActionEditorRegistry.usageLabel(scanned.action());
            for (Reference reference : scanned.action().references()) {
                found.add(new ScannedReference(reference, label, scanned.actionNumber(),
                                               scanned.commandSpecification(), scanned.origin(), false));
            }
        }
        for (ScannedCondition scanned : scanConditions(adventureData, PreConditionData.class)) {
            if (scanned.condition() instanceof NotConditionData) {
                continue;
            }
            String label = ConditionEditorRegistry.usageLabel(scanned.condition());
            for (Reference reference : scanned.condition().references()) {
                found.add(new ScannedReference(reference, label, scanned.conditionNumber(),
                                               scanned.commandSpecification(), scanned.origin(), true));
            }
        }
        return found;
    }

    /**
     * Every command of the adventure, wherever it lives.
     *
     * @return the commands found, empty when the adventure is {@code null}
     */
    public static List<ScannedCommand> scanCommands(AdventureData adventureData) {
        List<ScannedCommand> found = new ArrayList<>();
        walk(adventureData,
             (command, commandSpec, origin) -> found.add(new ScannedCommand(command, commandSpec, origin)));
        return found;
    }

    /**
     * All preconditions of the given type in the adventure, including those wrapped in a Not.
     *
     * @return the conditions found, empty when the adventure is {@code null}
     */
    public static <T extends PreConditionData> List<ScannedCondition> scanConditions(AdventureData adventureData,
                                                                                    Class<T> conditionType) {
        List<ScannedCondition> found = new ArrayList<>();
        walk(adventureData, (command, commandSpec, origin) -> {
            if (command.getPreConditions() == null) {
                return;
            }
            int conditionNumber = 1;
            for (PreConditionData condition : command.getPreConditions()) {
                collectConditions(condition, conditionType, conditionNumber, commandSpec, origin, found);
                conditionNumber++;
            }
        });
        return found;
    }

    private static <T extends PreConditionData> void collectConditions(PreConditionData condition,
                                                                       Class<T> conditionType, int conditionNumber,
                                                                       String commandSpec, Origin origin,
                                                                       List<ScannedCondition> found) {
        if (condition == null) {
            return;
        }
        if (conditionType.isInstance(condition)) {
            found.add(new ScannedCondition(condition, conditionNumber, commandSpec, origin));
        }
        if (condition instanceof NotConditionData not) {
            collectConditions(not.getPreCondition(), conditionType, conditionNumber, commandSpec, origin, found);
        }
    }

    /** Hands every command of the adventure to the visitor. */
    private static void walk(AdventureData adventureData, CommandVisitor visitor) {
        if (adventureData == null) {
            return;
        }

        Set<ItemData> visitedItems = Collections.newSetFromMap(new IdentityHashMap<>());

        Map<String, LocationData> locations = adventureData.getLocationData();
        if (locations != null) {
            for (Map.Entry<String, LocationData> locationEntry : locations.entrySet()) {
                scanLocation(locationEntry.getKey(), locationEntry.getValue(), visitedItems, visitor);
            }
        }

        Origin noLocation = new Origin(null, null, null);
        scanItems(adventureData.getPlayerPocket(), "in pocket", noLocation, visitedItems, visitor);
        scanItems(adventureData.getUnplacedItems(), "not placed", noLocation, visitedItems, visitor);
        scanWorkflow(adventureData.getWorkflowData(), visitor);
    }

    private static void scanLocation(String locationId, LocationData location, Set<ItemData> visitedItems,
                                     CommandVisitor visitor) {
        if (location == null) {
            return;
        }
        String locationDesc = location.getDescriptionData() != null ?
                              location.getDescriptionData().getShortDescription() : null;
        Origin origin = new Origin(null, locationId, locationDesc);

        scanCommandProvider(location.getCommandProviderData(), origin, visitor);

        if (location.getDirectionsData() != null) {
            for (DirectionData direction : location.getDirectionsData()) {
                scanDirection(direction, locationId, locationDesc, visitor);
            }
        }

        if (location.getItemContainerData() != null) {
            // The location's own container is only a holder - what it holds is what can carry commands.
            scanItemList(location.getItemContainerData().getItems(), null, origin, visitedItems, visitor);
        }
    }

    private static void scanDirection(DirectionData direction, String locationId, String locationDesc,
                                      CommandVisitor visitor) {
        if (direction == null || direction.getCommandData() == null) {
            return;
        }
        String name = describe(direction.getDescriptionData());
        if (name.isEmpty()) {
            name = specOf(direction.getCommandData());
        }
        visitor.visit(direction.getCommandData(), specOf(direction.getCommandData()),
                      new Origin("Direction '" + name + "'", locationId, locationDesc));
    }

    /**
     * Scans an item container's items, and the items inside any nested container.
     *
     * @param container   the container whose items to scan; {@code null} is ignored
     * @param placeSuffix text appended to each item's label, e.g. {@code in pocket}; {@code null} for none
     */
    private static void scanItems(ItemContainerData container, String placeSuffix, Origin place,
                                  Set<ItemData> visitedItems, CommandVisitor visitor) {
        if (container != null) {
            scanItemList(container.getItems(), placeSuffix, place, visitedItems, visitor);
        }
    }

    private static void scanItemList(List<ItemData> items, String placeSuffix, Origin place,
                                     Set<ItemData> visitedItems, CommandVisitor visitor) {
        if (items == null) {
            return;
        }
        for (ItemData item : items) {
            // Items can be null when an earlier builder's reference leads nowhere;
            // the identity set guards against shared items.
            if (item == null || !visitedItems.add(item)) {
                continue;
            }
            String label = "Item '" + itemName(item) + "'" + (placeSuffix == null ? "" : " (" + placeSuffix + ")");
            scanCommandProvider(item.getCommandProviderData(),
                                new Origin(label, place.locationId(), place.locationDescription(), item.getId()),
                                visitor);
            scanCommandProvider(item.getOrdersData(), new Origin(label + " order", place.locationId(),
                                                                 place.locationDescription(), item.getId()),
                                visitor);
            if (item instanceof ItemContainerData nested) {
                scanItemList(nested.getItems(), placeSuffix, place, visitedItems, visitor);
            }
        }
    }

    private static void scanWorkflow(WorkflowData workflow, CommandVisitor visitor) {
        if (workflow == null) {
            return;
        }
        scanCommandList(workflow.getCommands(), new Origin("Workflow II entry", null, null), visitor);
        scanCommandList(workflow.getInterceptorCommands(), new Origin("Response", null, null), visitor);
        scanCommandList(workflow.getWorkflowOne(), new Origin("Workflow I entry", null, null), visitor);
        if (workflow.getSubWorkflows() != null) {
            for (SubWorkflowData subWorkflow : workflow.getSubWorkflows()) {
                if (subWorkflow != null) {
                    String source = "Sub-workflow '" + subWorkflow.getName() + "' entry";
                    scanCommandList(subWorkflow.getCommands(),
                                    new Origin(source, null, null, null, subWorkflow.getId()), visitor);
                }
            }
        }
    }

    private static void scanCommandList(List<CommandData> commands, Origin origin, CommandVisitor visitor) {
        if (commands == null) {
            return;
        }
        for (CommandData command : commands) {
            if (command != null) {
                visitor.visit(command, specOf(command), origin);
            }
        }
    }

    private static void scanCommandProvider(CommandProviderData provider, Origin origin, CommandVisitor visitor) {
        if (provider == null || provider.getAvailableCommands() == null) {
            return;
        }
        for (CommandChainData chain : provider.getAvailableCommands().values()) {
            if (chain != null && chain.getCommands() != null && !chain.getCommands().isEmpty()) {
                // A chain is listed under the trigger of its first command
                String commandSpec = specOf(chain.getCommands().getFirst());
                for (CommandData command : chain.getCommands()) {
                    if (command != null) {
                        visitor.visit(command, commandSpec, origin);
                    }
                }
            }
        }
    }

    private static String specOf(CommandData command) {
        return command == null || command.getCommandDescription() == null
               ? null : command.getCommandDescription().getCommandSpecification();
    }

    private static String itemName(ItemData item) {
        String name = describe(item.getDescriptionData());
        return name.isEmpty() ? item.getId() : name;
    }

    private static String describe(DescriptionData descriptionData) {
        return descriptionData == null ? "" : DescriptionTexts.getDescriptionText(descriptionData).trim();
    }
}
