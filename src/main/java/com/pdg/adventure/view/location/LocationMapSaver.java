package com.pdg.adventure.view.location;

import com.vaadin.flow.component.notification.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.server.storage.service.AdventureService;

/** Saves what a world map dialog changed and tells the author if that failed instead of failing silently. */
final class LocationMapSaver {
    private static final Logger LOG = LoggerFactory.getLogger(LocationMapSaver.class);

    private LocationMapSaver() {
    }

    /**
     * Saves the adventure with its locations, new ones included. A failure is logged and shown to the author, who is
     * asked to reload the map because it may show changes that were not stored.
     */
    static void saveAdventure(AdventureService aService, AdventureData anAdventure) {
        try {
            aService.saveAdventureData(anAdventure);
        } catch (RuntimeException e) {
            LOG.error("Could not save the world map", e);
            Notification.show("Could not save the world map (" + e.getMessage() + "). Reload the map to see what was "
                              + "stored.", 8000, Notification.Position.MIDDLE);
        }
    }
}
