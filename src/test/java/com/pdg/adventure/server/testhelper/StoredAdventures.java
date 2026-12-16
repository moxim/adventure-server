package com.pdg.adventure.server.testhelper;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.SoundContentData;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;

/**
 * An adventure with nested containers, and the export file (format version 2) that was recorded of it while locations,
 * containers and items were still stored in collections of their own. The file cannot be written again: the builder
 * that wrote it is gone, so do not edit it.
 */
public final class StoredAdventures {
    private static final String FORMAT_TWO_FILE = "/storage/adventure-format-2.json";

    private StoredAdventures() {
        // don't instantiate me
    }

    /**
     * Cellar (start) and attic. The cellar holds a lamp and a chest, the chest a bag, the bag a coin; the pocket holds
     * a key. Every location, container, item, word, picture, sound and command has a fixed id. Not saved anywhere.
     */
    public static AdventureData nested() {
        VocabularyData vocabulary = new VocabularyData();
        vocabulary.setId("vocabulary-nested");
        Word take = word(vocabulary.createWord("take", Word.Type.VERB));
        Word grab = word(vocabulary.createSynonym("grab", take));
        Word go = word(vocabulary.createWord("go", Word.Type.VERB));
        Word old = word(vocabulary.createWord("old", Word.Type.ADJECTIVE));

        AdventureData adventure = new AdventureData(vocabulary);
        adventure.setId("adventure-nested");
        adventure.setTitle("Nested");

        ItemData coin = item(new ItemData(), "coin", old, vocabulary);
        coin.setContainable(true);
        coin.setWeight(2);
        ItemContainerData bag = item(new ItemContainerData(""), "bag", null, vocabulary);
        bag.setContainable(true);
        bag.setMaxSize(3);
        put(coin, bag);
        ItemContainerData chest = item(new ItemContainerData(""), "chest", old, vocabulary);
        chest.setMaxWeight(40);
        chest.setOrdersData(commands("chest-order", command("command-order", grab, null, coin.getDescriptionData().getNoun())));
        put(bag, chest);
        ItemData lamp = item(new ItemData(), "lamp", null, vocabulary);
        lamp.setWearable(true);
        lamp.setLumen(60);

        LocationData cellar = location("cellar", old, vocabulary);
        put(lamp, cellar.getItemContainerData());
        put(chest, cellar.getItemContainerData());
        cellar.setLumen(10);
        cellar.setMapColumn(2);
        cellar.setMapRow(3);
        LocationData attic = location("attic", null, vocabulary);

        ItemContainerData pocket = new ItemContainerData("your pocket");
        pocket.setId("box-pocket");
        ItemData key = item(new ItemData(), "key", null, vocabulary);
        put(key, pocket);
        adventure.setPlayerPocket(pocket);

        cellar.setCommandProviderData(commands("chain-take", command("command-take", take, old,
                coin.getDescriptionData().getNoun(), new MoveItemActionData("item-coin", "box-pocket"))));
        DirectionData up = new DirectionData();
        up.setId("exit-up");
        up.setDestinationId("loc-attic");
        up.getDescriptionData().setNoun(attic.getDescriptionData().getNoun());
        up.setCommandData(command("command-up", go, null, attic.getDescriptionData().getNoun()));
        cellar.getDirectionsData().add(up);

        PictureData picture = new PictureData();
        picture.setId("picture-cellar");
        picture.setAdventureId(adventure.getId());
        picture.setName("cellar.png");
        picture.setContentType("image/png");
        picture.setPictureContent(TestSupporter.pictureContent("content-cellar", new byte[] {1, 2, 3}));
        adventure.getPictureData().put(picture.getId(), picture);
        cellar.setPictureId(picture.getId());

        SoundContentData audio = new SoundContentData();
        audio.setId("content-door");
        audio.setContent(new byte[] {4, 5, 6});
        SoundData sound = new SoundData();
        sound.setId("sound-door");
        sound.setAdventureId(adventure.getId());
        sound.setName("door");
        sound.setContent(audio);
        adventure.getSoundData().put(sound.getId(), sound);

        Map<String, LocationData> locations = new LinkedHashMap<>();
        locations.put(cellar.getId(), cellar);
        locations.put(attic.getId(), attic);
        locations.values().forEach(location -> setOwner(location.getItemContainerData(), location.getId()));
        setOwner(pocket, null);
        adventure.setLocationData(locations);
        adventure.setCurrentLocationId("loc-cellar");
        return adventure;
    }

    /** The bytes of the recorded export file. */
    public static byte[] formatTwoFile() {
        try (InputStream file = StoredAdventures.class.getResourceAsStream(FORMAT_TWO_FILE)) {
            return file.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The documents of the recorded file by collection; every call reads them anew. */
    public static Map<String, List<Document>> formatTwoDocuments() {
        Document documents = Document.parse(new String(formatTwoFile(), StandardCharsets.UTF_8))
                                     .get("documents", Document.class);
        Map<String, List<Document>> result = new LinkedHashMap<>();
        documents.keySet().forEach(collection -> result.put(collection, documents.getList(collection, Document.class)));
        return result;
    }

    /** Puts the recorded documents into the database the way the earlier builder stored them. */
    public static void insertFormatTwo(MongoTemplate aMongoTemplate) {
        formatTwoDocuments().forEach(
                (collection, documents) -> aMongoTemplate.getCollection(collection).insertMany(documents));
    }

    private static Word word(Word aWord) {
        aWord.setId("word-" + aWord.getText());
        return aWord;
    }

    private static <T extends ItemData> T item(T anItem, String aNoun, Word anAdjective, VocabularyData aVocabulary) {
        anItem.setId("item-" + aNoun);
        anItem.setAdventureId("adventure-nested");
        anItem.setDescriptionData(description(aNoun, anAdjective, aVocabulary));
        return anItem;
    }

    private static LocationData location(String aNoun, Word anAdjective, VocabularyData aVocabulary) {
        LocationData location = new LocationData();
        location.setId("loc-" + aNoun);
        location.setDescriptionData(description(aNoun, anAdjective, aVocabulary));
        ItemContainerData container = new ItemContainerData(location.getId());
        container.setId("box-" + aNoun);
        location.setItemContainerData(container);
        return location;
    }

    private static DescriptionData description(String aNoun, Word anAdjective, VocabularyData aVocabulary) {
        DescriptionData description = new DescriptionData("the " + aNoun, "A long look at the " + aNoun + ".");
        description.setId("description-" + aNoun);
        description.setNoun(word(aVocabulary.createWord(aNoun, Word.Type.NOUN)));
        description.setAdjective(anAdjective);
        return description;
    }

    private static CommandData command(String anId, Word aVerb, Word anAdjective, Word aNoun, ActionData... someActions) {
        CommandData command = new CommandData(new CommandDescriptionData(aVerb, anAdjective, aNoun));
        command.setId(anId);
        command.setActions(new ArrayList<>(List.of(someActions)));
        return command;
    }

    private static CommandProviderData commands(String aChainId, CommandData aCommand) {
        CommandProviderData provider = TestSupporter.createCommandProvider(aChainId, aCommand);
        CommandChainData chain = provider.getAvailableCommands().get(aChainId);
        chain.setId(aChainId);
        return provider;
    }

    private static void put(ItemData anItem, ItemContainerData aContainer) {
        anItem.setParentContainerId(aContainer.getId());
        aContainer.getItems().add(anItem);
    }

    private static void setOwner(ItemContainerData aContainer, String aLocationId) {
        for (ItemData item : aContainer.getItems()) {
            item.setLocationId(aLocationId);
            if (item instanceof ItemContainerData holder) {
                setOwner(holder, aLocationId);
            }
        }
    }
}
