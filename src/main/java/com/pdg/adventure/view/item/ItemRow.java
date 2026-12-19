package com.pdg.adventure.view.item;

import com.pdg.adventure.api.Describable;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.view.support.ItemTree;

/** An item as {@link AllItemsMenuView} lists it, with the place it starts in. */
public class ItemRow implements Describable {

    private final transient ItemTree.Placed placed;
    private final String startsIn;

    public ItemRow(ItemTree.Placed aPlaced, String aStartsIn) {
        placed = aPlaced;
        startsIn = aStartsIn;
    }

    @Override
    public String getId() {
        return placed.item().getId();
    }

    @Override
    public void setId(String anId) {
        placed.item().setId(anId);
    }

    @Override
    public String getAdjective() {
        return placed.item().getDescriptionData().getSafeAdjective();
    }

    @Override
    public String getNoun() {
        return placed.item().getDescriptionData().getSafeNoun();
    }

    @Override
    public String getBasicDescription() {
        return null;
    }

    @Override
    public String getEnrichedBasicDescription() {
        return null;
    }

    @Override
    public String getShortDescription() {
        return placed.item().getDescriptionData().getShortDescription();
    }

    @Override
    public String getLongDescription() {
        return null;
    }

    @Override
    public String getEnrichedShortDescription() {
        return null;
    }

    public String getStartsIn() {
        return startsIn;
    }

    public String getContainable() {
        return placed.item().isContainable() ? VocabularyData.YES_TEXT : VocabularyData.NO_TEXT;
    }

    public String getWearable() {
        return placed.item().isWearable() ? VocabularyData.YES_TEXT : VocabularyData.NO_TEXT;
    }

    public String getWorn() {
        return placed.item().isWorn() ? VocabularyData.YES_TEXT : VocabularyData.NO_TEXT;
    }

    public ItemTree.Placed getPlaced() {
        return placed;
    }
}
