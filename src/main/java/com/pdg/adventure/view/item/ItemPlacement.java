package com.pdg.adventure.view.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.ItemTree;

/**
 * The places an item can start in, and moving it from one to another: not placed, in the player's pocket, in a
 * location, or in an item that holds things.
 */
final class ItemPlacement {

    static final String NOT_PLACED = "Not placed";

    private static final String INTO_ITSELF = "An item cannot be moved into itself or into something it holds.";

    private ItemPlacement() {
        // static rules only
    }

    /** A list an item can be in, and what the author reads for it. */
    record Place(ItemContainerData container, String label) {
    }

    /** Every place: not placed, the pocket, the locations, then the items that hold things, the last two by label. */
    static List<Place> places(AdventureData anAdventure) {
        List<Place> outermost = outermostPlaces(anAdventure);
        List<Place> holders = new ArrayList<>();
        for (Place place : outermost) {
            for (ItemTree.Placed placed : ItemTree.under(place.container())) {
                if (placed.item() instanceof ItemContainerData holder) {
                    holders.add(new Place(holder, AdventureContents.containerLabel(anAdventure, holder)
                                                  + " (" + place.label() + ")"));
                }
            }
        }
        holders.sort(byLabel());
        List<Place> result = new ArrayList<>(outermost);
        result.addAll(holders);
        return result;
    }

    /** The places that are not inside an item. */
    private static List<Place> outermostPlaces(AdventureData anAdventure) {
        List<Place> result = new ArrayList<>();
        result.add(new Place(anAdventure.getUnplacedItems(), NOT_PLACED));
        if (anAdventure.getPlayerPocket() != null) {
            result.add(new Place(anAdventure.getPlayerPocket(),
                                 AdventureContents.containerLabel(anAdventure, anAdventure.getPlayerPocket())));
        }
        anAdventure.getLocationData().values().stream().map(LocationData::getItemContainerData)
                   .filter(Objects::nonNull)
                   .map(container -> new Place(container, AdventureContents.containerLabel(anAdventure, container)))
                   .sorted(byLabel()).forEach(result::add);
        return result;
    }

    private static Comparator<Place> byLabel() {
        return Comparator.comparing(Place::label, String.CASE_INSENSITIVE_ORDER);
    }

    /** The places the item can be moved to: not where it already is, nor into itself or something it holds. */
    static List<Place> destinations(AdventureData anAdventure, ItemTree.Placed anItem) {
        return places(anAdventure).stream()
                                  .filter(place -> !isSame(place.container(), anItem.parent()))
                                  .filter(place -> !isOrIsInside(place.container(), anItem.item()))
                                  .toList();
    }

    /** What the author reads for the place an item is in. */
    static String startsIn(AdventureData anAdventure, ItemContainerData aParent) {
        return places(anAdventure).stream().filter(place -> isSame(place.container(), aParent)).findFirst()
                                  .map(Place::label)
                                  .orElseGet(() -> AdventureContents.containerLabel(anAdventure, aParent));
    }

    /** Where an item is, as the header of its editor says it: "Not placed", "in Location ...", "in Item ...". */
    static String placeInHeader(AdventureData anAdventure, ItemContainerData aParent) {
        if (isSame(aParent, anAdventure.getUnplacedItems())) {
            return NOT_PLACED;
        }
        if (isSame(aParent, anAdventure.getPlayerPocket())) {
            return "in " + AdventureContents.containerLabel(anAdventure, aParent);
        }
        return locationWithContainer(anAdventure, aParent)
                .map(location -> "in Location " + DescriptionTexts.nameOf(location))
                .orElseGet(() -> "in Item " + DescriptionTexts.nameOf(aParent));
    }

    /** The pocket, a location's container or an item that holds things; never the list of items that are not placed. */
    static Optional<ItemContainerData> findContainer(AdventureData anAdventure, String anId) {
        return AdventureContents.collectAllContainers(anAdventure).stream()
                                .filter(container -> container.getId().equals(anId)).findFirst();
    }

    /** The location the container belongs to or lies in, at any depth. */
    static Optional<LocationData> locationOf(AdventureData anAdventure, ItemContainerData aContainer) {
        return anAdventure.getLocationData().values().stream()
                          .filter(location -> location.getItemContainerData() != null)
                          .filter(location -> isSame(location.getItemContainerData(), aContainer)
                                              || ItemTree.find(location.getItemContainerData(), aContainer.getId())
                                                         .isPresent())
                          .findFirst();
    }

    /**
     * Why the item cannot be moved there; empty if it can. As for a Create action, "Can be picked up" does not matter,
     * and as for Move Item, neither does the weight.
     */
    static Optional<String> reasonAgainst(AdventureData anAdventure, ItemData anItem, ItemContainerData aDestination) {
        if (isOrIsInside(aDestination, anItem)) {
            return Optional.of(INTO_ITSELF);
        }
        if (!isSame(aDestination, anAdventure.getUnplacedItems())) {
            int limit = limitOf(anAdventure, aDestination);
            if (aDestination.getItems().stream().filter(Objects::nonNull).count() >= limit) {
                return Optional.of("'%s' already holds its maximum of %d thing(s)."
                                           .formatted(nameOf(anAdventure, aDestination), limit));
            }
        }
        if (levelOf(anAdventure, aDestination) + levelsIn(anItem) > ItemContainerData.MAX_DEPTH) {
            return Optional.of("Containers can be nested at most %d deep.".formatted(ItemContainerData.MAX_DEPTH));
        }
        return Optional.empty();
    }

    private static int limitOf(AdventureData anAdventure, ItemContainerData aContainer) {
        return locationWithContainer(anAdventure, aContainer).map(LocationData::getMaxItems)
                                                             .orElseGet(aContainer::getMaxSize);
    }

    /** The location whose own container this is. */
    static Optional<LocationData> locationWithContainer(AdventureData anAdventure,
                                                        ItemContainerData aContainer) {
        return anAdventure.getLocationData().values().stream()
                          .filter(location -> isSame(location.getItemContainerData(), aContainer)).findFirst();
    }

    private static String nameOf(AdventureData anAdventure, ItemContainerData aContainer) {
        return holderAround(anAdventure, aContainer).isPresent()
                ? DescriptionTexts.getDescriptionText(aContainer.getDescriptionData()).trim()
                : AdventureContents.containerLabel(anAdventure, aContainer);
    }

    /** How deep the container is: 1 for one that is not inside an item, one more for each holder around it. */
    private static int levelOf(AdventureData anAdventure, ItemContainerData aContainer) {
        int level = 1;
        Optional<ItemContainerData> outer = holderAround(anAdventure, aContainer);
        while (outer.isPresent()) {
            level++;
            outer = holderAround(anAdventure, outer.get());
        }
        return level;
    }

    /** The container in whose list this one is; empty for a container that is not an item. */
    private static Optional<ItemContainerData> holderAround(AdventureData anAdventure, ItemContainerData aContainer) {
        return ItemTree.all(anAdventure).stream().filter(placed -> isSame(placed.item(), aContainer)).findFirst()
                       .map(ItemTree.Placed::parent);
    }

    /** How many levels of containers the item adds where it is put: none if it holds nothing. */
    private static int levelsIn(ItemData anItem) {
        if (!(anItem instanceof ItemContainerData holder)) {
            return 0;
        }
        return 1 + holder.getItems().stream().filter(Objects::nonNull).mapToInt(ItemPlacement::levelsIn)
                         .max().orElse(0);
    }

    /** Writes into the item where it is. What it holds stays in it, but is in another location now, too. */
    static void assignTo(AdventureData anAdventure, ItemData anItem, ItemContainerData aParent) {
        String locationId = locationOf(anAdventure, aParent).map(LocationData::getId).orElse(null);
        anItem.setParentContainerId(aParent.getId());
        withContents(anItem).forEach(item -> item.setLocationId(locationId));
    }

    private static List<ItemData> withContents(ItemData anItem) {
        List<ItemData> result = new ArrayList<>();
        result.add(anItem);
        if (anItem instanceof ItemContainerData holder) {
            ItemTree.under(holder).forEach(placed -> result.add(placed.item()));
        }
        return result;
    }

    /**
     * Moves the item, with what it holds, to the end of another list. An item that leaves the pocket is no longer
     * worn. Ask {@link #reasonAgainst} first.
     *
     * @return puts everything back as it was, for a move that could not be saved
     */
    static Runnable move(AdventureData anAdventure, ItemTree.Placed anItem, ItemContainerData aDestination) {
        ItemData item = anItem.item();
        ItemContainerData source = anItem.parent();
        int oldIndex = indexOf(source, item);
        String oldParentId = item.getParentContainerId();
        boolean wasWorn = item.isWorn();
        Map<String, String> oldLocationIds = new HashMap<>();
        withContents(item).forEach(moved -> oldLocationIds.put(moved.getId(), moved.getLocationId()));

        source.getItems().remove(oldIndex);
        aDestination.getItems().add(item);
        assignTo(anAdventure, item, aDestination);
        if (isSame(source, anAdventure.getPlayerPocket())) {
            item.setWorn(false);
        }

        return () -> {
            aDestination.getItems().remove(indexOf(aDestination, item));
            source.getItems().add(oldIndex, item);
            item.setParentContainerId(oldParentId);
            item.setWorn(wasWorn);
            withContents(item).forEach(moved -> moved.setLocationId(oldLocationIds.get(moved.getId())));
        };
    }

    private static int indexOf(ItemContainerData aContainer, ItemData anItem) {
        List<ItemData> items = aContainer.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (isSame(items.get(i), anItem)) {
                return i;
            }
        }
        throw new IllegalStateException("Item " + anItem.getId() + " is not in container " + aContainer.getId());
    }

    private static boolean isOrIsInside(ItemContainerData aContainer, ItemData anItem) {
        if (aContainer == null) {
            return false;
        }
        return isSame(aContainer, anItem)
               || anItem instanceof ItemContainerData holder && ItemTree.find(holder, aContainer.getId()).isPresent();
    }

    private static boolean isSame(ItemData anItem, ItemData anOther) {
        return anItem != null && anOther != null && anItem.getId().equals(anOther.getId());
    }
}
