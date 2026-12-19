package com.pdg.adventure.server.testhelper;

import com.pdg.adventure.api.Containable;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.api.PreCondition;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Set;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureContentData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.BasicDescriptionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.basic.DescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.repository.AdventureRepository;
import com.pdg.adventure.server.storage.repository.PictureContentRepository;
import com.pdg.adventure.server.storage.repository.PictureRepository;
import com.pdg.adventure.server.storage.repository.SavedGameRepository;
import com.pdg.adventure.server.storage.repository.SoundContentRepository;
import com.pdg.adventure.server.storage.repository.SoundRepository;
import com.pdg.adventure.server.storage.repository.VocabularyRepository;
import com.pdg.adventure.server.storage.repository.WordRepository;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.BuilderVersion;
import com.pdg.adventure.server.storage.service.PictureService;
import com.pdg.adventure.server.storage.service.SoundService;
import com.pdg.adventure.view.support.ActionScanner;

public class TestSupporter {
    private TestSupporter() {
        // don't instantiate me
    }

    public static boolean conditionToBoolean(PreCondition aCondition) {
        final ExecutionResult executionResult = aCondition.check();
        return executionResult.getExecutionState() == ExecutionResult.State.SUCCESS;
    }

    public static boolean addItemToBoolean(Container aContainer, Containable anItem) {
        final ExecutionResult executionResult = aContainer.add(anItem);
        return executionResult.getExecutionState() == ExecutionResult.State.SUCCESS;
    }

    public static boolean removeItemToBoolean(Container aContainer, Containable anItem) {
        final ExecutionResult executionResult = aContainer.remove(anItem);
        return executionResult.getExecutionState() == ExecutionResult.State.SUCCESS;
    }

    public static boolean applyCommandToBoolean(Containable anItem, GenericCommandDescription aCommandDescription) {
        final ExecutionResult executionResult = anItem.applyCommand(aCommandDescription);
        return executionResult.getExecutionState() == ExecutionResult.State.SUCCESS;
    }


    public static CommandData createCommand(String anId, VocabularyData aVocabularyData) {
        final CommandData commandData = new CommandData();
        commandData.setId(anId);
        commandData.setCommandDescription(TestSupporter.createCommandDescriptionData(anId, aVocabularyData));
        return commandData;
    }

    public static CommandDescriptionData createCommandDescriptionData(String anId, VocabularyData aVocabularyData) {
        CommandDescriptionData result = new CommandDescriptionData();
        result.setId(anId);
        Word verb = new Word(anId + "_verb", Word.Type.VERB);
        result.setVerb(verb);
        Word adjective = new Word(anId + "_adjective", Word.Type.ADJECTIVE);
        result.setAdjective(adjective);
        Word noun = new Word(anId + "_noun", Word.Type.NOUN);
        result.setNoun(noun);

        aVocabularyData.addWord(verb);
        aVocabularyData.addWord(adjective);
        aVocabularyData.addWord(noun);

        return result;
    }

    /**
     * An adventure with two locations (cellar -> attic), a lamp in the cellar, a key in the pocket, a picture on the
     * cellar, a "take"/"grab" vocabulary, a message and the variable score=3. Not persisted: save the picture(s)
     * first, then the adventure. Persisted it is 1 adventure (which holds 2 locations, 4 containers and 2 items),
     * 1 picture, 1 vocabulary and 2 words.
     */
    public static AdventureData createSampleAdventure(String aTitle) {
        AdventureData adventure = new AdventureData();
        adventure.setTitle(aTitle);
        adventure.setFont(AdventureFont.MEDIEVAL_SHARP);

        Word take = adventure.getVocabularyData().createWord("take", Word.Type.VERB);
        adventure.getVocabularyData().createSynonym("grab", take);

        LocationData cellar = new LocationData();
        LocationData attic = new LocationData();
        ItemData lamp = new ItemData();
        lamp.setAdventureId(adventure.getId());
        lamp.setLocationId(cellar.getId());
        lamp.setParentContainerId(cellar.getItemContainerData().getId());
        cellar.getItemContainerData().getItems().add(lamp);

        DirectionData up = new DirectionData();
        up.setDestinationId(attic.getId());
        cellar.getDirectionsData().add(up);

        PictureData picture = new PictureData();
        picture.setAdventureId(adventure.getId());
        picture.setName("cellar.png");
        picture.setPictureContent(pictureContent("content-" + picture.getId(), new byte[] {1, 2, 3}));
        picture.setContentType("image/png");
        cellar.setPictureId(picture.getId());
        adventure.getPictureData().put(picture.getId(), picture);

        adventure.getLocationData().put(cellar.getId(), cellar);
        adventure.getLocationData().put(attic.getId(), attic);
        adventure.setCurrentLocationId(cellar.getId());

        ItemData key = new ItemData();
        key.setAdventureId(adventure.getId());
        adventure.getPlayerPocket().getItems().add(key);

        MessageData message = new MessageData("greeting", "hello");
        adventure.getMessages().put(message.getId(), message);

        adventure.getVariableData().addVariable("score", 3);
        return adventure;
    }

    /** An item called "a {noun}" whose noun is added to the vocabulary. It is in no container yet. */
    public static ItemData createItem(String anId, String aNoun, VocabularyData aVocabularyData) {
        Word noun = new Word(aNoun, Word.Type.NOUN);
        aVocabularyData.addWord(noun);
        DescriptionData description = new DescriptionData();
        description.setNoun(noun);
        description.setShortDescription("a " + aNoun);
        ItemData item = new ItemData();
        item.setId(anId);
        item.setDescriptionData(description);
        return item;
    }

    /** Puts the item among those that are nowhere at the start. */
    public static void addUnplaced(AdventureData anAdventure, ItemData anItem) {
        ItemContainerData unplaced = anAdventure.getUnplacedItems();
        anItem.setLocationId(null);
        anItem.setParentContainerId(unplaced.getId());
        unplaced.getItems().add(anItem);
    }

    /** A location, described by its id, that holds the given items. */
    public static LocationData createLocation(String anId, ItemData... someItems) {
        LocationData location = new LocationData();
        location.setId(anId);
        location.setDescriptionData(new DescriptionData(anId, anId));
        ItemContainerData container = new ItemContainerData(anId);
        container.setItems(new ArrayList<>(Arrays.asList(someItems)));
        location.setItemContainerData(container);
        return location;
    }

    /** An adventure with the given vocabulary and locations; the locations keep their order. */
    public static AdventureData createAdventure(String anId, VocabularyData aVocabularyData,
                                                LocationData... someLocations) {
        AdventureData adventure = new AdventureData();
        adventure.setId(anId);
        adventure.setVocabularyData(aVocabularyData);
        Map<String, LocationData> locations = new LinkedHashMap<>();
        for (LocationData location : someLocations) {
            locations.put(location.getId(), location);
        }
        adventure.setLocationData(locations);
        return adventure;
    }

    /** A command provider with one chain, stored under the given id, that holds the command. */
    public static CommandProviderData createCommandProvider(String aChainId, CommandData aCommand) {
        CommandChainData chain = new CommandChainData();
        chain.getCommands().add(aCommand);
        CommandProviderData provider = new CommandProviderData();
        provider.setAvailableCommands(new HashMap<>(Map.of(aChainId, chain)));
        return provider;
    }

    /** A user without roles, to put into the security context. */
    public static UserData createUser(String aUsername) {
        UserData user = new UserData();
        user.setUsername(aUsername);
        user.setRoles(Set.of());
        return user;
    }

    /** The image bytes of a picture, as the content document the picture refers to. */
    public static PictureContentData pictureContent(String anId, byte[] someBytes) {
        PictureContentData content = new PictureContentData();
        content.setId(anId);
        content.setContent(someBytes);
        return content;
    }

    /** A picture that holds the given bytes (not saved anywhere). */
    public static com.pdg.adventure.model.PictureData pictureWith(byte[] someBytes) {
        com.pdg.adventure.model.PictureData picture = new com.pdg.adventure.model.PictureData();
        picture.setPictureContent(pictureContent("content-" + picture.getId(), someBytes));
        return picture;
    }

    /** Saves the pictures of the adventure the way the application does: the content documents first. */
    public static void savePictures(MongoTemplate aMongoTemplate, AdventureData anAdventure) {
        anAdventure.getPictureData().values().forEach(picture -> {
            if (picture.getPictureContent() != null) {
                aMongoTemplate.save(picture.getPictureContent());
            }
            aMongoTemplate.save(picture);
        });
    }

    /** Saves the adventure and all it needs to be read again: pictures, sounds and words first, then the adventure. */
    public static void save(MongoTemplate aMongoTemplate, AdventureData anAdventure) {
        savePictures(aMongoTemplate, anAdventure);
        anAdventure.getSoundData().values().forEach(sound -> {
            if (sound.getContent() != null) {
                aMongoTemplate.save(sound.getContent());
            }
            aMongoTemplate.save(sound);
        });
        anAdventure.getVocabularyData().getWords().forEach(aMongoTemplate::save);
        aMongoTemplate.save(anAdventure.getVocabularyData());
        aMongoTemplate.save(anAdventure);
    }

    /** The service as the application wires it, for tests that only start the Mongo part of the context. */
    public static AdventureService adventureService(MongoTemplate aMongoTemplate) {
        return adventureService(aMongoTemplate,
                                new MongoRepositoryFactory(aMongoTemplate).getRepository(SavedGameRepository.class));
    }

    /** The same with another saved game repository, e.g. one that fails. */
    public static AdventureService adventureService(MongoTemplate aMongoTemplate,
                                                    SavedGameRepository aSavedGameRepository) {
        MongoRepositoryFactory factory = new MongoRepositoryFactory(aMongoTemplate);
        return new AdventureService(factory.getRepository(AdventureRepository.class),
                                    factory.getRepository(WordRepository.class),
                                    factory.getRepository(VocabularyRepository.class),
                                    new PictureService(factory.getRepository(PictureRepository.class),
                                                       factory.getRepository(PictureContentRepository.class)),
                                    new SoundService(factory.getRepository(SoundRepository.class),
                                                     factory.getRepository(SoundContentRepository.class)),
                                    aSavedGameRepository,
                                    BuilderVersion.of("1.2.3"), aMongoTemplate);
    }

    /** The words the adventure's texts and commands refer to that its vocabulary lacks, and so would not be saved. */
    public static List<Word> wordsOutsideVocabulary(AdventureData anAdventure) {
        List<Word> used = new ArrayList<>();
        anAdventure.getLocationData().values().forEach(location -> {
            addWords(location.getDescriptionData(), used);
            location.getDirectionsData().forEach(direction -> addWords(direction.getDescriptionData(), used));
            addWordsOfItems(location.getItemContainerData(), used);
        });
        addWordsOfItems(anAdventure.getPlayerPocket(), used);
        addWordsOfItems(anAdventure.getUnplacedItems(), used);
        ActionScanner.scanCommands(anAdventure).forEach(scanned -> {
            CommandDescriptionData description = scanned.command().getCommandDescription();
            addWords(description, used);
            used.add(description.getVerb());
        });
        List<String> known = anAdventure.getVocabularyData().getWords().stream().map(Word::getId).toList();
        return used.stream().filter(Objects::nonNull).filter(word -> !word.getText().isEmpty())
                   .filter(word -> !known.contains(word.getId())).toList();
    }

    private static void addWords(BasicDescriptionData aDescription, List<Word> someWords) {
        someWords.add(aDescription.getNoun());
        someWords.add(aDescription.getAdjective());
    }

    private static void addWordsOfItems(ItemContainerData aContainer, List<Word> someWords) {
        for (ItemData item : aContainer.getItems()) {
            addWords(item.getDescriptionData(), someWords);
            if (item instanceof ItemContainerData holder) {
                addWordsOfItems(holder, someWords);
            }
        }
    }
}
