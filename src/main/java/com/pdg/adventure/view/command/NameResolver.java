package com.pdg.adventure.view.command;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;

/**
 * Turns the ids an action or condition stores into the names an author knows: an item's or location's description,
 * "pocket" for the player's pocket, a message's summary, a picture's, sound's or sub-workflow's name. "?" when
 * nothing is set. Built once per adventure; used by {@link PreconditionActionFormatter} and the action editor entries.
 */
public final class NameResolver {
    private final Map<String, ItemData> itemsById;
    private final Map<String, LocationData> locationsById;
    private final Map<String, PictureData> picturesById;
    private final Map<String, SoundData> soundsById;
    private final Map<String, MessageData> messagesById;
    private final Map<String, SubWorkflowData> subWorkflowsById;
    private final String pocketId;

    public NameResolver(AdventureData adventureData) {
        itemsById = indexItems(adventureData);
        locationsById = adventureData.getLocationData() == null ? Map.of() : adventureData.getLocationData();
        picturesById = adventureData.getPictureData() == null ? Map.of() : adventureData.getPictureData();
        soundsById = adventureData.getSoundData() == null ? Map.of() : adventureData.getSoundData();
        messagesById = adventureData.getMessages() == null ? Map.of() : adventureData.getMessages();
        subWorkflowsById = indexSubWorkflows(adventureData);
        pocketId = adventureData.getPlayerPocket() == null ? null : adventureData.getPlayerPocket().getId();
    }

    public String sound(String soundId) {
        if (soundId == null || soundId.isBlank()) {
            return "?";
        }
        SoundData sound = soundsById.get(soundId);
        return sound == null ? "?" : sound.getName();
    }

    public String picture(String pictureId) {
        if (pictureId == null || pictureId.isBlank()) {
            return "?";
        }
        PictureData picture = picturesById.get(pictureId);
        return picture == null ? "?" : picture.getName();
    }

    public String subWorkflow(String subWorkflowId) {
        SubWorkflowData subWorkflow = subWorkflowsById.get(subWorkflowId);
        return subWorkflow == null ? "?" : txt(subWorkflow.getName());
    }

    /**
     * The summary of the referenced message; an id that matches no message is shown verbatim,
     * because at runtime it is then used as the literal message text.
     */
    public String message(String id) {
        MessageData message = id == null ? null : messagesById.get(id);
        if (message != null && message.getSummary() != null && !message.getSummary().isBlank()) {
            return message.getSummary();
        }
        return txt(id);
    }

    /** An item by name; "~" for the item the player typed. */
    public String itemName(boolean aTypedItem, String anItemId) {
        return aTypedItem ? VocabularyData.WILDCARD_NOUN : name(anItemId);
    }

    public String name(String id) {
        if (id == null || id.isBlank()) {
            return "?";
        }
        ItemData item = itemsById.get(id);
        if (item != null) {
            return DescriptionTexts.formatDescription(item);
        }
        LocationData location = locationsById.get(id);
        if (location != null) {
            return DescriptionTexts.getLocationsShortedDescription(location);
        }
        return id;
    }

    /** A place by its plain name: "pocket", a location (by its own id) or an item that holds things. */
    public String place(String id) {
        return id != null && id.equals(pocketId) ? "pocket" : name(id);
    }

    /**
     * A container's name for the formatted action: "pocket", the location the container belongs to, or else whatever
     * {@link #name} makes of the id.
     */
    public String container(String id) {
        if (id == null || id.isBlank()) {
            return "?";
        }
        if (pocketId != null && pocketId.equals(id)) {
            return "pocket";
        }
        return locationsById.values().stream()
                            .filter(l -> l.getItemContainerData() != null && id.equals(l.getItemContainerData().getId()))
                            .findFirst()
                            .map(DescriptionTexts::getLocationsShortedDescription)
                            .orElseGet(() -> itemsById.get(id) instanceof ItemContainerData
                                    ? "Contents of " + name(id) : name(id));
    }

    public static String txt(String s) {
        return (s == null || s.isBlank()) ? "?" : s;
    }

    public static String num(Number n) {
        return n == null ? "?" : String.valueOf(n);
    }

    private static Map<String, SubWorkflowData> indexSubWorkflows(AdventureData data) {
        Map<String, SubWorkflowData> map = new HashMap<>();
        if (data.getWorkflowData() != null) {
            data.getWorkflowData().getSubWorkflows().forEach(s -> map.put(s.getId(), s));
        }
        return map;
    }

    private static Map<String, ItemData> indexItems(AdventureData data) {
        Map<String, ItemData> map = new HashMap<>();
        AdventureContents.collectAllItems(data).forEach(i -> map.put(i.getId(), i));
        return map;
    }
}
