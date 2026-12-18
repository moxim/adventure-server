package com.pdg.adventure.view.item;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;

/** The item editor's rules about an item's form and its place, kept apart from the form itself. */
final class ItemForms {

    private ItemForms() {
    }

    /**
     * An item that holds things is another class of data than one that does not. Answers the item itself, or a copy
     * in the other form if "Can hold things" was changed.
     */
    static ItemData inChosenForm(ItemData anItem, ItemViewModel aModel) {
        ItemData form = anItem;
        if (aModel.isCanHoldThings() != (anItem instanceof ItemContainerData)) {
            form = aModel.isCanHoldThings() ? new ItemContainerData(anItem.getId()) : new ItemData();
            anItem.copyAttributesTo(form);
        }
        if (form instanceof ItemContainerData holder) {
            holder.setMaxSize(aModel.getMaxThings());
            holder.setMaxWeight(aModel.getMaxWeight());
        }
        return form;
    }

    /** Puts the item in the place of the one with its id, else at the end. */
    static void putInto(ItemContainerData aParent, ItemData anItem) {
        List<ItemData> items = aParent.getItems();
        for (int i = 0; i < items.size(); i++) {
            ItemData item = items.get(i);
            if (item != null && item.getId().equals(anItem.getId())) {
                items.set(i, anItem);
                return;
            }
        }
        items.add(anItem);
    }

    /** What is in an item, or put there by a command, would be left without a place if it stopped holding things. */
    // TODO: Review needed — the item's own commands that name its contents block unticking too, although they do not
    //  block deleting the item.
    static Optional<String> reasonToKeepHolding(AdventureData anAdventure, ItemData anItem) {
        if (!(anItem instanceof ItemContainerData holder)) {
            return Optional.empty();
        }
        long held = holder.getItems().stream().filter(Objects::nonNull).count();
        if (held > 0) {
            return Optional.of("it still holds " + held + " thing(s)");
        }
        int uses = ItemUsageTracker.findContentsUsages(anAdventure, holder.getId()).size();
        return uses > 0 ? Optional.of(uses + " command(s) use its contents") : Optional.empty();
    }
}
