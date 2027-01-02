package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.DirectionData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.AutoTakeActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.server.location.GenericDirection;
import com.pdg.adventure.server.mapper.AdventureMapper;
import com.pdg.adventure.server.mapper.CommandChainMapper;
import com.pdg.adventure.server.mapper.CommandDescriptionMapper;
import com.pdg.adventure.server.mapper.CommandMapper;
import com.pdg.adventure.server.mapper.CommandProviderMapper;
import com.pdg.adventure.server.mapper.DescriptionMapper;
import com.pdg.adventure.server.mapper.DirectionMapper;
import com.pdg.adventure.server.mapper.ItemContainerMapper;
import com.pdg.adventure.server.mapper.ItemMapper;
import com.pdg.adventure.server.mapper.LocationMapper;
import com.pdg.adventure.server.mapper.VariableMapper;
import com.pdg.adventure.server.mapper.VocabularyMapper;
import com.pdg.adventure.server.mapper.WorkflowMapper;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.support.TestMappings;

/**
 * A word the author has used in commands, conditions and items becomes a synonym of another one afterwards. The parser
 * hands over the root word, so what is stored has to be found by the root, too; the player still reads the stored word.
 */
class StoredSynonymsTest {

    private final List<String> told = new ArrayList<>();
    private final AdventureData data = new AdventureData();
    private final LocationData hall = new LocationData();
    private VocabularyData words;
    private Word take;
    private Word apple;

    @BeforeEach
    void setUp() {
        data.setId("adv-1");
        data.setCurrentLocationId("hall");
        data.getPlayerPocket().setId("pocket");
        data.getPlayerPocket().setMaxSize(5);
        words = data.getVocabularyData();
        take = words.createWord("take", Word.Type.VERB);
        apple = words.createWord("apple", Word.Type.NOUN);
        addLocation(hall, "hall");
        hall.setLumen(50);
    }

    @ParameterizedTest
    @ValueSource(strings = {"take apple", "get apple"})
    void aResponse_answersTheRootAndTheSynonym(String aLine) {
        data.getWorkflowData().getInterceptorCommands().add(message("Yum.", take, null, apple));
        becomesSynonymOf(take, "get");

        assertThat(type(aLine)).contains("Yum.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"take apple", "get apple", "grab apple"})
    void aChainOfSynonyms_isFollowedToItsEnd(String aLine) {
        data.getWorkflowData().getInterceptorCommands().add(message("Yum.", take, null, apple));
        becomesSynonymOf(take, "get");
        becomesSynonymOf(words.findWord("get").orElseThrow(), "grab"); // as after Skip: take -> get -> grab

        assertThat(type(aLine)).contains("Yum.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"take red apple", "take crimson fruit"})
    void adjectivesAndNouns_areFoundByTheirRoot(String aLine) {
        Word red = words.createWord("red", Word.Type.ADJECTIVE);
        data.getWorkflowData().getInterceptorCommands().add(message("Yum.", take, red, apple));
        becomesSynonymOf(red, "crimson");
        becomesSynonymOf(apple, "fruit");

        assertThat(type(aLine)).contains("Yum.");
    }

    @Test
    void commandsOfALocation_thatComeToMeanTheSame_areBothKept() {
        Word get = words.createWord("get", Word.Type.VERB);
        addTo(hall.getCommandProviderData(), message("First.", take, null, apple));
        addTo(hall.getCommandProviderData(), message("Second.", get, null, apple));
        take.setSynonym(get);

        assertThat(type("take apple")).contains("First.", "Second.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"slowly take apple on old table", "gently take apple upon ancient desk"})
    void conditionsOnOtherWords_areFoundByTheirRoot(String aLine) {
        Word on = words.createWord("on", Word.Type.PREPOSITION);
        Word slowly = words.createWord("slowly", Word.Type.ADVERB);
        Word old = words.createWord("old", Word.Type.ADJECTIVE);
        Word table = words.createWord("table", Word.Type.NOUN);
        PrepositionConditionData preposition = new PrepositionConditionData();
        preposition.setPrepositionText("on");
        AdverbConditionData adverb = new AdverbConditionData();
        adverb.setAdverbText("slowly");
        Adjective2ConditionData adjective2 = new Adjective2ConditionData();
        adjective2.setAdjective2Text("old");
        Noun2ConditionData noun2 = new Noun2ConditionData();
        noun2.setNoun2Text("table");
        CommandData command = message("Yum.", take, null, apple);
        command.getPreConditions().addAll(List.<PreConditionData>of(preposition, adverb, adjective2, noun2));
        data.getWorkflowData().getInterceptorCommands().add(command);
        becomesSynonymOf(on, "upon");
        becomesSynonymOf(slowly, "gently");
        becomesSynonymOf(old, "ancient");
        becomesSynonymOf(table, "desk");

        assertThat(type(aLine)).contains("Yum.");
        told.clear();
        assertThat(type("take apple on old table")).doesNotContain("Yum.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"take red apple", "take crimson fruit"})
    void anItem_isFoundByItsRoot_butKeepsItsName(String aLine) {
        Word red = words.createWord("red", Word.Type.ADJECTIVE);
        ItemData item = addApple(hall);
        item.getDescriptionData().setAdjective(red);
        CommandData takeAny = command(take, null, words.ensureWildcardNoun());
        takeAny.addAction(new AutoTakeActionData());
        data.getWorkflowData().getInterceptorCommands().add(takeAny);
        becomesSynonymOf(red, "crimson");
        becomesSynonymOf(apple, "fruit");

        RunContext run = load();
        play(run, aLine);

        Item mapped = run.world().item("apple-1");
        assertThat(run.game().getPocket().getContents()).extracting(thing -> thing.getId()).containsExactly("apple-1");
        assertThat(mapped.getBasicDescription()).isEqualTo("red apple");
        assertThat(mapped.getEnrichedShortDescription()).isEqualTo("a red apple");
        assertThat(told).anyMatch(text -> text.contains("red apple"))
                        .noneMatch(text -> text.contains("crimson") || text.contains("fruit"));
    }

    @Test
    void aFailedHereCondition_namesTheItemAsTheAuthorDid() {
        LocationData cave = new LocationData();
        addLocation(cave, "cave");
        addApple(cave);
        HereConditionData here = new HereConditionData();
        here.setThingId("apple-1");
        CommandData command = message("Yum.", take, null, apple);
        command.getPreConditions().add(here);
        data.getWorkflowData().getInterceptorCommands().add(command);
        becomesSynonymOf(apple, "fruit");

        assertThat(type("take apple")).contains(SystemMessageKey.SM26.defaultText().formatted("apple"));
    }

    @Test
    void anExit_isFollowedByTheRoot_butKeepsItsWords() {
        Word enter = words.createWord("enter", Word.Type.VERB);
        Word cavern = words.createWord("cavern", Word.Type.NOUN);
        LocationData cave = new LocationData();
        addLocation(cave, "cave");
        cave.getDescriptionData().setNoun(cavern);
        hall.getDirectionsData().add(exit("plain", enter, cavern, false));
        hall.getDirectionsData().add(exit("mentioned", words.createWord("climb", Word.Type.VERB), cavern, true));
        becomesSynonymOf(enter, "go");
        becomesSynonymOf(cavern, "grotto");

        RunContext run = load();

        assertThat(run.game().getCurrentLocation().getDirections())
                .extracting(direction -> ((GenericDirection) direction).getLongDescription())
                .containsExactlyInAnyOrder("You may enter the cavern.", "You may climb the cavern.");
        play(run, "go grotto");
        assertThat(run.game().getCurrentLocation().getId()).isEqualTo("cave");
    }

    private DirectionData exit(String anId, Word aVerb, Word aNoun, boolean isMentioned) {
        DirectionData exit = new DirectionData();
        exit.setId(anId);
        exit.setDestinationId("cave");
        exit.setDestinationMustBeMentioned(isMentioned);
        MovePlayerActionData move = new MovePlayerActionData();
        move.setLocationId("cave");
        CommandData command = command(aVerb, null, aNoun);
        command.addAction(move);
        exit.setCommandData(command);
        return exit;
    }

    private void becomesSynonymOf(Word aWord, String aNewRoot) {
        aWord.setSynonym(words.createWord(aNewRoot, aWord.getType()));
    }

    private CommandData message(String aText, Word aVerb, Word anAdjective, Word aNoun) {
        MessageData message = new MessageData(aText, aText);
        message.setId(aText);
        data.getMessages().put(aText, message);
        MessageActionData action = new MessageActionData();
        action.setMessageId(aText);
        CommandData command = command(aVerb, anAdjective, aNoun);
        command.addAction(action);
        return command;
    }

    private static CommandData command(Word aVerb, Word anAdjective, Word aNoun) {
        return new CommandData(new CommandDescriptionData(aVerb, anAdjective, aNoun));
    }

    private static void addTo(CommandProviderData aProvider, CommandData aCommand) {
        CommandChainData chain = new CommandChainData();
        chain.getCommands().add(aCommand);
        aProvider.getAvailableCommands().put(chain.getId(), chain);
    }

    private ItemData addApple(LocationData aLocation) {
        ItemData item = new ItemData();
        item.setId("apple-1");
        item.setContainable(true);
        item.getDescriptionData().setNoun(apple);
        item.setParentContainerId(aLocation.getItemContainerData().getId());
        aLocation.getItemContainerData().getItems().add(item);
        return item;
    }

    private void addLocation(LocationData aLocation, String anId) {
        aLocation.setId(anId);
        aLocation.getDescriptionData().setShortDescription(anId);
        aLocation.getItemContainerData().setId(anId + "-items");
        data.getLocationData().put(anId, aLocation);
    }

    private List<String> type(String aLine) {
        play(load(), aLine);
        return told;
    }

    private void play(RunContext aRun, String aLine) {
        aRun.game().setOutputSink(text -> told.addAll(text.lines().toList()));
        new GameLoop(new Parser(aRun.vocabulary()), aRun.game(), aRun.variables()).processCommand(aLine);
    }

    private RunContext load() {
        CommandMapper commands = new CommandMapper(new CommandDescriptionMapper(), TestMappings.actions(),
                                                   TestMappings.conditions());
        CommandProviderMapper providers = new CommandProviderMapper(new CommandChainMapper(commands));
        DescriptionMapper descriptions = new DescriptionMapper();
        ItemContainerMapper containers = new ItemContainerMapper(descriptions, new ItemMapper(descriptions, providers));
        LocationMapper locations = new LocationMapper(descriptions, containers, new DirectionMapper(commands),
                                                      providers);
        AdventureMapper adventures = new AdventureMapper(new VocabularyMapper(), locations, containers,
                                                         new VariableMapper());
        return new RunLoader(adventures, new WorkflowMapper(commands))
                .load(data, new GameContext.RunIdentity("player-1", "adv-1", "Demo", "1.0"), Map.of());
    }
}
