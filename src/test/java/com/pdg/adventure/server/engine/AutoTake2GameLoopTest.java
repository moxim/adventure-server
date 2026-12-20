package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.api.PreCondition;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.server.action.AbstractAction;
import com.pdg.adventure.server.action.AutoTake2Action;
import com.pdg.adventure.server.action.AutoTakeAction;
import com.pdg.adventure.server.action.DoAllAction;
import com.pdg.adventure.server.action.SpeakAction;
import com.pdg.adventure.server.condition.CarriedCondition;
import com.pdg.adventure.server.condition.HereCondition;
import com.pdg.adventure.server.condition.NotCondition;
import com.pdg.adventure.server.condition.Noun2Condition;
import com.pdg.adventure.server.condition.PrepositionCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommand;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.parser.GenericCommandProvider;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/**
 * {@code take coin out of bag}, set up as the handbook says: the entries for the bag have the preconditions "out" and
 * "bag", the normal ones the precondition Not "out". (Break would not do: a refusal does not reach it.)
 */
class AutoTake2GameLoopTest {

    private static final String CANNOT = SystemMessageKey.SM8.defaultText();
    private static final String HANDS_FULL = SystemMessageKey.SM27.defaultText();

    private final List<String> told = new ArrayList<>();
    private final Map<String, Item> allItems = new HashMap<>();
    private Vocabulary vocabulary;
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;
    private GenericContainer pocket;
    private GenericContainer roomItems;
    private GenericContainer bag;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setOutputSink(text -> told.addAll(text.lines().filter(line -> !line.isBlank()).toList()));
        pocket = new GenericContainer(new DescriptionProvider("Items of your pocket"), 10);
        gameContext.setPocket(pocket);
        roomItems = new GenericContainer(new DescriptionProvider("room items"), 10);
        DescriptionProvider room = new DescriptionProvider("room");
        Location location = new Location(room, roomItems);
        location.setLight(50);
        gameContext.setCurrentLocation(location);

        vocabulary = new Vocabulary();
        for (String verb : List.of("take", "say")) {
            vocabulary.createNewWord(verb, Word.Type.VERB);
        }
        for (String noun : List.of("all", "coin", "statue", "coat", "lamp", "key", "bag", "robot", "sea")) {
            vocabulary.createNewWord(noun, Word.Type.NOUN);
        }
        vocabulary.createNewWord("gold", Word.Type.ADJECTIVE);
        vocabulary.createNewWord("silver", Word.Type.ADJECTIVE);
        vocabulary.createNewWord("out", Word.Type.PREPOSITION);
        vocabulary.createNewWord("to", Word.Type.PREPOSITION);

        workflow = gameContext.setUpWorkflows();
        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, new VariableProvider());

        bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
        allItems.put(bag.getId(), bag);
        roomItems.add(bag);
        respondForTheBag("take ~", takeFrom(bag, "bag"));
        respondForTheBag("take all", new DoAllAction(DoAllScope.INSIDE, bag, gameContext));
        respondNormally("take ~", new AutoTakeAction(gameContext, allItems));
        respondNormally("take all", new DoAllAction(DoAllScope.HERE, null, gameContext));
    }

    @Test
    void fromTheBag() {
        Item coin = in(bag, item("coin"));

        type("take coin out bag");

        assertThat(pocket.getContents()).containsExactly(coin);
        assertThat(bag.getContents()).isEmpty();
        assertThat(told).containsExactly(taken("coin"));
    }

    @Test
    void theOneInTheBag_wins() {
        Item inBag = in(bag, item("coin"));
        Item here = in(roomItems, item("coin"));
        Item carried = in(pocket, item("coin"));

        type("take coin out bag");

        assertThat(pocket.getContents()).containsExactly(carried, inBag);
        assertThat(roomItems.getContents()).containsExactly(bag, here);
        assertThat(told).containsExactly(taken("coin"));
    }

    @Test
    void severalInTheBag_asks() {
        Item gold = in(bag, item("gold", "coin"));
        Item silver = in(bag, item("silver", "coin"));

        type("take coin out bag");

        assertThat(bag.getContents()).containsExactly(gold, silver);
        assertThat(told).containsExactly(SystemMessageKey.SM61.defaultText().formatted("coin", "take"));
    }

    @Test
    void theAdjective_tellsThemApart() {
        Item gold = in(bag, item("gold", "coin"));
        Item silver = in(bag, item("silver", "coin"));

        type("take silver coin out bag");

        assertThat(pocket.getContents()).containsExactly(silver);
        assertThat(bag.getContents()).containsExactly(gold);
    }

    @Test
    void anAdjectiveFoundElsewhere_isHonoured() {
        Item gold = in(bag, item("gold", "coin"));
        in(pocket, item("silver", "coin"));

        type("take silver coin out bag");

        assertThat(bag.getContents()).containsExactly(gold);
        assertThat(told).containsExactly(SystemMessageKey.SM25.defaultText().formatted("silver coin"));
    }

    @Test
    void fixedInTheBag() {
        Item statue = new Item(new DescriptionProvider("statue"), false);
        allItems.put(statue.getId(), statue);
        bag.place(statue);

        type("take statue out bag");

        assertThat(bag.getContents()).containsExactly(statue);
        assertThat(told).containsExactly(CANNOT);
    }

    @Test
    void fullHands() {
        Item coin = in(bag, item("coin"));
        pocket.setMaxSize(0);

        type("take coin out bag");

        assertThat(bag.getContents()).containsExactly(coin);
        assertThat(told).containsExactly(HANDS_FULL);
    }

    @Test
    void tooHeavy() {
        Item coin = in(bag, item("coin"));
        coin.setWeight(5);
        pocket.setMaxWeight(4);

        type("take coin out bag");

        assertThat(bag.getContents()).containsExactly(coin);
        assertThat(told).containsExactly(SystemMessageKey.SM43.defaultText().formatted("coin"));
    }

    @Test
    void fromACarriedBag_weighsNothingMore() {
        carryTheBag();
        Item coin = in(bag, item("coin"));
        coin.setWeight(5);
        pocket.setMaxWeight(pocket.getCarriedWeight());

        type("take coin out bag");

        assertThat(pocket.getContents()).containsExactly(bag, coin);
        assertThat(told).containsExactly(taken("coin"));
    }

    @Test
    void alreadyCarried() {
        Item coin = in(pocket, item("coin"));

        type("take coin out bag");

        assertThat(pocket.getContents()).containsExactly(coin);
        assertThat(told).containsExactly(alreadyHave("coin"));
    }

    @Test
    void carriedAndHere_saysCarried() {
        in(pocket, item("coin"));
        in(roomItems, item("coin"));

        type("take coin out bag");

        assertThat(told).containsExactly(alreadyHave("coin"));
    }

    @Test
    void onlyHere() {
        Item coin = in(roomItems, item("coin"));

        type("take coin out bag");

        assertThat(roomItems.getContents()).containsExactly(bag, coin);
        assertThat(told).containsExactly(SystemMessageKey.SM45.defaultText().formatted("coin", "bag"));
    }

    @Test
    void elsewhere() {
        item("coin");

        type("take coin out bag");

        assertThat(told).containsExactly(noneIn("bag"));
    }

    @Test
    void noItem() {
        type("take sea out bag");

        assertThat(told).containsExactly(CANNOT);
    }

    @Test
    void noNoun() {
        respond("take", takeFrom(bag, "bag"));

        type("take");

        assertThat(told).containsExactly(noneIn("bag"));
    }

    /** The parser drops words it does not know, so the bag is the first noun and not the second. */
    @Test
    void unknownWord_doesNotTakeTheBag() {
        type("take xyzzy out bag");

        assertThat(roomItems.getContents()).containsExactly(bag);
        assertThat(told).containsExactly(CANNOT);
    }

    @Test
    void theNormalTake_isUnchanged() {
        Item inBag = in(bag, item("coin"));
        Item here = in(roomItems, item("coin"));

        type("take coin");

        assertThat(pocket.getContents()).containsExactly(here);
        assertThat(bag.getContents()).containsExactly(inBag);
    }

    @Test
    void outOf_worksWhileOfIsUnknown() {
        Item coin = in(bag, item("coin"));

        type("take coin out of bag");

        assertThat(pocket.getContents()).containsExactly(coin);
    }

    @Test
    void outOf_worksWhileOfMeansOut() {
        vocabulary.createSynonym("of", "out");
        Item coin = in(bag, item("coin"));

        type("take coin out of bag");

        assertThat(pocket.getContents()).containsExactly(coin);
    }

    /** The parser keeps the last preposition. The handbook warns of this. */
    @Test
    void ofAsItsOwnPreposition_hidesOut() {
        vocabulary.createNewWord("of", Word.Type.PREPOSITION);
        Item coin = in(bag, item("coin"));

        type("take coin out of bag");

        assertThat(bag.getContents()).containsExactly(coin);
    }

    @Test
    void from_worksWhileItMeansOut() {
        vocabulary.createSynonym("from", "out");
        Item coin = in(bag, item("coin"));
        in(roomItems, item("coin"));

        type("take coin from bag");

        assertThat(pocket.getContents()).containsExactly(coin);
    }

    /** As the handbook says: a holder that can be picked up needs its entry twice, with Here and with Carried. */
    @Test
    void aHolderThatMustBeWithinReach_hereOrCarried() {
        vocabulary.createNewWord("chest", Word.Type.NOUN);
        GenericContainer chest = new GenericContainer(new DescriptionProvider("chest"), 10, true);
        allItems.put(chest.getId(), chest);
        respondFor("chest", "take ~", takeFrom(chest, "chest"), new HereCondition(chest, gameContext));
        respondFor("chest", "take ~", takeFrom(chest, "chest"), new CarriedCondition(chest, gameContext));
        Item coin = in(chest, item("coin"));
        Item lamp = in(chest, item("lamp"));

        type("take coin out of chest");
        assertThat(pocket.getContents()).as("the chest is elsewhere").isEmpty();

        roomItems.add(chest);
        type("take coin out of chest");
        assertThat(pocket.getContents()).as("the chest is here").containsExactly(coin);

        roomItems.remove(chest);
        pocket.add(chest);
        type("take lamp out of chest");
        assertThat(pocket.getContents()).as("the chest is carried").containsExactly(coin, chest, lamp);
    }

    @Test
    void thePocket_isCalledPocket() {
        item("coin");
        typed("coin");

        assertThat(takeFrom(pocket, "Items of your pocket").execute().getResultMessage()).isEqualTo(noneIn("pocket"));
    }

    @Test
    void ownPocket_alreadyHasIt() {
        Item coat = wornCoat();
        typed("coat");

        ExecutionResult result = takeFrom(pocket, "pocket").execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage()).isEqualTo(alreadyHave("coat"));
        assertThat(coat.isWorn()).isTrue();
    }

    @Test
    void aCharacter_takesFromThePlayer() {
        GenericContainer robot = robotTakingFromThePlayer();
        Item coin = in(pocket, item("coin"));

        type("say to robot \"take coin\"");

        assertThat(robot.getContents()).containsExactly(coin);
        assertThat(pocket.getContents()).isEmpty();
    }

    @Test
    void aCharacter_doesNotTakeWhatIsWorn() {
        GenericContainer robot = robotTakingFromThePlayer();
        Item coat = wornCoat();

        type("say to robot \"take coat\"");

        assertThat(robot.getContents()).isEmpty();
        assertThat(pocket.getContents()).containsExactly(coat);
        assertThat(coat.isWorn()).isTrue();
        assertThat(told).hasSize(1).first().asString().contains(CANNOT);
    }

    @Test
    void aCharacterWithoutHands_cannot() {
        Item coin = in(bag, item("coin"));
        gameContext.setActor(in(roomItems, item("statue")));
        typed("coin");

        assertThat(takeFrom(bag, "bag").execute().getResultMessage()).isEqualTo(CANNOT);
        assertThat(bag.getContents()).containsExactly(coin);
    }

    @Test
    void aCharacterThatIsNowhere_cannot() {
        Item coin = in(bag, item("coin"));
        gameContext.setActor(new GenericContainer(new DescriptionProvider("robot"), 10, true));
        typed("coin");

        assertThat(takeFrom(bag, "bag").execute().getResultMessage()).isEqualTo(CANNOT);
        assertThat(bag.getContents()).containsExactly(coin);
    }

    @Test
    void takeAllOutOfBag_takesBothCoins() {
        Item one = in(bag, item("coin"));
        Item other = in(bag, item("coin"));
        Item lamp = in(roomItems, item("lamp"));

        type("take all out bag");

        assertThat(pocket.getContents()).containsExactly(one, other);
        assertThat(roomItems.getContents()).containsExactly(bag, lamp);
        assertThat(told).containsExactly(taken("coin"), taken("coin"));
    }

    @Test
    void takeAllOutOfBag_endsWithFullHands() {
        Item coin = in(bag, item("coin"));
        Item lamp = in(bag, item("lamp"));
        Item key = in(bag, item("key"));
        pocket.setMaxSize(1);

        type("take all out bag");

        assertThat(pocket.getContents()).containsExactly(coin);
        assertThat(bag.getContents()).containsExactly(lamp, key);
        assertThat(told).containsExactly(taken("coin"), HANDS_FULL);
    }

    @Test
    void workflowTwo_seesTheTypedWords() {
        in(bag, item("coin"));
        List<String> nouns = new ArrayList<>();
        GenericCommandDescription any = new GenericCommandDescription("");
        workflow.addWorkflowTwoEntry(any, new GenericCommand(any, new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                nouns.add(gameContext.getCurrentNoun());
                return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
            }
        }));

        type("take all out bag");

        assertThat(nouns).containsExactly("all");
    }

    // --- set-up ---

    private void type(String aLine) {
        gameLoop.processCommand(aLine);
    }

    private void typed(String aNoun) {
        gameContext.setCurrentVerb("take");
        gameContext.setCurrentNoun(aNoun);
    }

    private Action takeFrom(Container aPlace, String aName) {
        return new AutoTake2Action(aPlace, aName, gameContext, allItems);
    }

    private void respond(String someWords, Action anAction) {
        GenericCommandDescription words = words(someWords);
        workflow.addResponse(words, new GenericCommand(words, anAction));
    }

    private void respondForTheBag(String someWords, Action anAction) {
        respondFor("bag", someWords, anAction);
    }

    private void respondFor(String aHolder, String someWords, Action anAction, PreCondition... someConditions) {
        GenericCommandDescription words = words(someWords);
        GenericCommand command = new GenericCommand(words, anAction);
        command.addPreCondition(new PrepositionCondition("out", gameContext));
        command.addPreCondition(new Noun2Condition(aHolder, gameContext));
        for (PreCondition condition : someConditions) {
            command.addPreCondition(condition);
        }
        workflow.addResponse(words, command);
    }

    private void respondNormally(String someWords, Action anAction) {
        GenericCommandDescription words = words(someWords);
        GenericCommand command = new GenericCommand(words, anAction);
        command.addPreCondition(new NotCondition(new PrepositionCondition("out", gameContext)));
        workflow.addResponse(words, command);
    }

    private static GenericCommandDescription words(String someWords) {
        String[] parts = someWords.split(" ");
        String noun = parts.length == 1 ? "" : parts[1];
        return new GenericCommandDescription(parts[0], "~".equals(noun) ? VocabularyData.WILDCARD_NOUN : noun);
    }

    private GenericContainer robotTakingFromThePlayer() {
        GenericContainer robot = new GenericContainer(new DescriptionProvider("robot"), 10, true);
        robot.setOrders(new GenericCommandProvider());
        allItems.put(robot.getId(), robot);
        roomItems.add(robot);
        robot.getOrders().addCommand(new GenericCommand(words("take ~"), takeFrom(pocket, "pocket")));
        respond("say ~", new SpeakAction(gameContext, allItems));
        return robot;
    }

    private void carryTheBag() {
        roomItems.remove(bag);
        pocket.add(bag);
    }

    private Item wornCoat() {
        Item coat = in(pocket, item("coat"));
        coat.setIsWearable(true);
        coat.setIsWorn(true);
        return coat;
    }

    private Item item(String aNoun) {
        return item("", aNoun);
    }

    private Item item(String anAdjective, String aNoun) {
        Item item = new Item(new DescriptionProvider(anAdjective, aNoun), true);
        allItems.put(item.getId(), item);
        return item;
    }

    private static Item in(Container aContainer, Item anItem) {
        aContainer.add(anItem);
        return anItem;
    }

    private static String taken(String aName) {
        return SystemMessageKey.SM36.defaultText().formatted(aName);
    }

    private static String alreadyHave(String aName) {
        return SystemMessageKey.SM25.defaultText().formatted(aName);
    }

    private static String noneIn(String aPlace) {
        return SystemMessageKey.SM52.defaultText().formatted(aPlace);
    }
}
