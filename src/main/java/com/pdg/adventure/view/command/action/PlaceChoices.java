package com.pdg.adventure.view.command.action;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;

/** The places an action can name: the player's pocket, a location (by its own id), or an item that holds things. */
final class PlaceChoices {

    private PlaceChoices() {
    }

    static List<ThingData> of(AdventureData anAdventure) {
        List<ThingData> places = new ArrayList<>();
        if (anAdventure.getPlayerPocket() != null) {
            places.add(anAdventure.getPlayerPocket());
        }
        places.addAll(anAdventure.getLocationData().values());
        AdventureContents.collectAllItems(anAdventure).stream()
                         .filter(ItemContainerData.class::isInstance).forEach(places::add);
        return places;
    }

    static String label(AdventureData anAdventure, ThingData aPlace) {
        return aPlace instanceof ItemContainerData holder ? AdventureContents.containerLabel(anAdventure, holder)
                                                          : DescriptionTexts.formatDescription((LocationData) aPlace);
    }
}
