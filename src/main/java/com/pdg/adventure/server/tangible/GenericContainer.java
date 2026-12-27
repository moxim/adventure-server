package com.pdg.adventure.server.tangible;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import com.pdg.adventure.api.*;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.CommandMatcher;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;

public class GenericContainer extends Item implements Container {

    @Getter
    @Setter
    private int maxSize;

    /** {@link Integer#MAX_VALUE} = unlimited; only an ABILITY action lowers it (it is not part of the authored data). */
    @Getter
    @Setter
    private int maxWeight = Integer.MAX_VALUE;

    private List<Containable> contents;
    private final boolean holdingItem;

    /** Storage that is not a thing of its own: a location's item container, the pocket. */
    public GenericContainer(DescriptionProvider aDescriptionProvider, int aMaxSize) {
        super(aDescriptionProvider, false);
        maxSize = aMaxSize;
        contents = new LinkedList<>();
        holdingItem = false;
    }

    /** An item that holds things, e.g. a bag or a character: it lies in a container like any other item. */
    public GenericContainer(DescriptionProvider aDescriptionProvider, int aMaxSize, boolean isContainable) {
        super(aDescriptionProvider, isContainable);
        maxSize = aMaxSize;
        contents = new LinkedList<>();
        holdingItem = true;
    }

    @Override
    public List<Containable> getContents() {
        return new ArrayList<>(contents);
    }

    @Override
    public void setContents(List<? extends Containable> aContainableList) {
        contents = new ArrayList<>(aContainableList);
    }

    @Override
    public int getSize() {
        return contents.size();
    }

    /** A container weighs what it weighs itself plus what is in it, however deeply. */
    @Override
    public int getWeight() {
        return super.getWeight() + getCarriedWeight();
    }

    @Override
    public int getCarriedWeight() {
        int result = 0;
        for (Containable containable : contents) {
            if (containable instanceof Item item) {
                result += item.getWeight();
            }
        }
        return result;
    }

    @Override
    public boolean contains(Containable aThing) {
        // Membership of a known object — must match by identity (id-based equals), never by
        // description: distinct items may share adjective and noun (e.g. two "suit" items).
        // Description-based lookup is what findItemByShortDescription is for.
        return contents.contains(aThing);
    }

    @Override
    public Containable findItemByShortDescription(String anAdjective, String aNoun) {
        Containable result = null;
        for (Containable containable : contents) {
            if (containable.getNoun().equals(aNoun) &&
                (VocabularyData.EMPTY_STRING.equals(anAdjective) || containable.getAdjective().equals(anAdjective))) {
                result = containable;
                break;
            }
        }
        return result;
    }

    @Override
    public boolean isEmpty() {
        return contents.isEmpty();
    }

    @Override
    public String listContents() {
        StringBuilder sb = new StringBuilder();

        if (!isEmpty()) {
            for (int i = 0; i < contents.size() - 1; i++) {
                sb.append(getDescription(contents.get(i))).append(", ").append(System.getProperty("line.separator"));
            }
            sb.append(getDescription(contents.getLast())).append(".");
        } else {
            sb.append("nothing.");
        }

        return sb.toString();
    }

    /** An item that can hold things also lists them, or says that there are none; storage is not described itself. */
    @Override
    public String getLongDescription() {
        String description = super.getLongDescription();
        if (!holdingItem) {
            return description;
        }
        return description + System.lineSeparator()
               + SystemMessageKey.SM85.defaultText().formatted(getStrippedBasicDescription())
               + System.lineSeparator() + (isEmpty() ? SystemMessageKey.SM53.defaultText() : listContents());
    }

    private String getDescription(Describable aThing) {
//        if (holdsDirections) {
//            return aThing.getShortDescription();
//        }
        return aThing.getEnrichedShortDescription();
    }

    @Override
    public ExecutionResult add(Containable anItem) {
        return put(anItem, anItem.isContainable());
    }

    @Override
    public ExecutionResult place(Containable aThing) {
        return put(aThing, true);
    }

    private ExecutionResult put(Containable anItem, boolean isAllowed) {
        ExecutionResult result = new CommandExecutionResult();
        String itemDescription = anItem.getEnrichedBasicDescription();
        String containerDescription = getEnrichedBasicDescription();

        if (contents.contains(anItem)) {
            result.setResultMessage(SystemMessageKey.SM64.defaultText().formatted(itemDescription, containerDescription));
        } else if (!isAllowed || isOrIsInside(anItem)) {
            result.setResultMessage(SystemMessageKey.SM65.defaultText().formatted(anItem.getStrippedBasicDescription(),
                                                                                 getStrippedBasicDescription()));
        } else if (contents.size() >= maxSize) {
            result.setResultMessage(SystemMessageKey.SM54.defaultText().formatted(containerDescription));
        } else {
            contents.add(anItem);
            anItem.setParentContainer(this);
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        return result;
    }

    /** Whether the thing is this container or one this container is in: putting it in here would close a circle. */
    private boolean isOrIsInside(Containable aThing) {
        Item current = this;
        while (current != null) {
            if (current == aThing) {
                return true;
            }
            current = current.getParentContainer() instanceof Item outer ? outer : null;
        }
        return false;
    }

    @Override
    public ExecutionResult remove(Containable anItem) {
        ExecutionResult result = new CommandExecutionResult();
        if (!contents.remove(anItem)) {
            String itemDescription = anItem.getEnrichedBasicDescription();
            String containerDescription = getEnrichedBasicDescription();
            result.setResultMessage(SystemMessageKey.SM52.defaultText().formatted(itemDescription, containerDescription));
        } else {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
            anItem.setParentContainer(null);
        }
        return result;
    }

    @Override
    public List<CommandChain> getMatchingCommandChain(CommandDescription aCommandDescription) {
        // TODO: Review needed — design call 11 speaks of "here" and "carried" only; that the commands of held things
        //  do not run either was decided while building.
        if (holdingItem) {
            // What an item holds is out of the player's reach, and so are the commands of those things.
            return super.getMatchingCommandChain(aCommandDescription);
        }
        List<CommandChain> result = new ArrayList<>();
        final List<Containable> items = ItemIdentifier.findItems(this, aCommandDescription);
        result.addAll(CommandMatcher.getMatchingCommands(items, aCommandDescription));
        // the following is needed for any commands that do not apply to items nor directions,
        // but may have been assigned to the location - oh really? this is not a location, but a container.
        // Could it have commands that do not apply to items, but to the container itself?
        // So we need to check those as well.
        result.addAll(super.getMatchingCommandChain(aCommandDescription));
        return result;
    }

    @Override
    public String toString() {
        return "GenericContainer{" +
               "maxSize=" + maxSize +
               ", maxWeight=" + maxWeight +
//               ", holdsDirections=" + holdsDirections +
               ", contents=" + contents +
               ", " + super.toString() +
               '}';
    }
}
