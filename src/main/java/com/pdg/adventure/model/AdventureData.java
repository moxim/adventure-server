package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.basic.DatedData;

@Document(collection = "adventures")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class AdventureData extends DatedData {
    private String title;

    // Embedded, like the locations with their containers and items: they belong to this adventure only.
    private ItemContainerData playerPocket;

    // The items that are nowhere at the start, for a Create action to bring into play. Only a list: no place a player,
    // an action or a URL can name, and without a limit. Adventures saved before it existed have an empty one.
    private ItemContainerData unplacedItems;

    private Map<String, LocationData> locationData;

    @DBRef(lazy = false)
    private Map<String, PictureData> pictureData;

    // The mp3 sounds of this adventure: the sound documents are loaded with it, their audio bytes are not (lazy
    // reference inside SoundData). Documents saved before sounds existed read as an empty map.
    @DBRef(lazy = false)
    private Map<String, SoundData> soundData;
    // The id of the picture (a key of pictureData) the author shows as this adventure's world map; null while
    // none is chosen. A plain id like LocationData.pictureId, so deleting the picture cannot leave a broken reference.
    private String worldMapPictureId;
    private String currentLocationId;

    @DBRef(lazy = false)
    private VocabularyData vocabularyData;

    // Embedded (not @DBRef): owned 1:1 by this adventure, never queried or shared independently -
    // see MessageData/SystemMessageData Javadoc.
    private Map<String, MessageData> messages;

    private Map<String, SystemMessageData> systemMessages;

    // The builder version that last wrote this adventure (null until the first save by a version that stamps it);
    // see AdventureService.saveAdventureData. Saved games record it so load can warn about a mismatch.
    private String builderVersion;

    // Variable names are free text and may contain characters that are
    // illegal in Mongo field names ('.', leading '$').
    private VariableData variableData;

    private String notes; // to outline a story or whatever

    private WorkflowData workflowData;

    // The font of the run view's game text. Stored as the constant's name; documents saved before fonts
    // existed have no such field and keep the constructor's DEFAULT.
    private AdventureFont font;

    public AdventureData() {
        this(new VocabularyData());
    }

    public AdventureData(VocabularyData aVocabularyData) {
        title = "";
        playerPocket = new ItemContainerData("your pocket");
        unplacedItems = new ItemContainerData("nowhere");
        locationData = new HashMap<>();
        pictureData = new HashMap<>();
        soundData = new HashMap<>();
        vocabularyData = aVocabularyData;
        messages = new HashMap<>();
        systemMessages = new HashMap<>();
        currentLocationId = "";
        notes = "";
        workflowData = new WorkflowData();
        variableData = new VariableData(new HashMap<>());
        font = AdventureFont.DEFAULT;
    }

    /** True if the start location is set and still one of this adventure's locations, i.e. a run can begin. */
    public boolean hasStartLocation() {
        return currentLocationId != null && !currentLocationId.isBlank()
               && locationData != null && locationData.containsKey(currentLocationId);
    }

    /** Never null: an absent or null stored value means {@link AdventureFont#DEFAULT}. */
    public AdventureFont getFont() {
        return font == null ? AdventureFont.DEFAULT : font;
    }

    public void setFont(AdventureFont aFont) {
        font = aFont == null ? AdventureFont.DEFAULT : aFont;
    }

    /** The names of all variables defined for this adventure. */
    public List<String> variableNames() {
        return variableData.getVariableNames();
    }

}
