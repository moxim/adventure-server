package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.action.DoAllScope;
import com.pdg.adventure.server.action.*;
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

/** {@code take all}, {@code drop all}, {@code wear all}, {@code remove all}: one command for everything that fits. */
class DoAllGameLoopTest {

    private static final String CANNOT = SystemMessageKey.SM8.defaultText();
    private static final String HANDS_FULL = SystemMessageKey.SM27.defaultText();
    private static final String NOTHING = SystemMessageKey.SM84.defaultText();

    private final List<String> told = new ArrayList<>();
    private final Map<String, Item> allItems = new HashMap<>();
    private final VariableProvider variables = new VariableProvider();
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;
    private GenericContainer pocket;
    private GenericContainer roomItems;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setOutputSink(text -> told.addAll(text.lines().filter(line -> !line.isBlank()).toList()));
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        gameContext.setPocket(pocket);
        roomItems = new GenericContainer(new DescriptionProvider("room items"), 10);
        gameContext.setCurrentLocation(location("room", roomItems));

        Vocabulary vocabulary = new Vocabulary();
        for (String verb : List.of("take", "drop", "wear", "remove", "empty", "put", "say", "go", "west")) {
            vocabulary.createNewWord(verb, Word.Type.VERB);
        }
        for (String noun : List.of("all", "lamp", "coin", "statue", "coat", "hat", "apple", "bag", "chest", "key",
                                   "anvil", "ticket", "robot")) {
            vocabulary.createNewWord(noun, Word.Type.NOUN);
        }
        vocabulary.createNewWord("brass", Word.Type.ADJECTIVE);
        for (String preposition : List.of("except", "in", "to")) {
            vocabulary.createNewWord(preposition, Word.Type.PREPOSITION);
        }
        vocabulary.createNewWord("and", Word.Type.CONJUNCTION);

        workflow = gameContext.setUpWorkflows();
        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, variables);
        respond("take all", doAll(DoAllScope.HERE));
        respond("drop all", doAll(DoAllScope.DROPPABLE));
        respond("wear all", doAll(DoAllScope.WEARABLE));
        respond("remove all", doAll(DoAllScope.WORN));
        respond("drop ~", new AutoDropAction(gameContext, allItems));
        respond("wear ~", new AutoWearAction(gameContext, allItems));
        respond("remove ~", new AutoRemoveAction(gameContext, allItems));
    }

    @Test
    void takeAll_takesWhatCanBePickedUp() {
        autoTake();
        Item lamp = here("lamp");
        Item statue = fixedHere("statue");
        Item coin = here("coin");

        type("take all");

        assertThat(pocket.getContents()).containsExactly(lamp, coin);
        assertThat(roomItems.getContents()).containsExactly(statue);
        assertThat(told).containsExactly(taken("lamp"), taken("coin"));
    }

    @Test
    void dropAll_leavesWhatIsWorn() {
        Item coat = worn("coat");
        Item lamp = carried("lamp");

        type("drop all");

        assertThat(roomItems.getContents()).containsExactly(lamp);
        assertThat(pocket.getContents()).containsExactly(coat);
        assertThat(coat.isWorn()).isTrue();
        assertThat(told).containsExactly("I've dropped the lamp.");
    }

    @Test
    void wearAll_skipsWhatCannotBeWorn() {
        Item coat = carried("coat");
        coat.setIsWearable(true);
        worn("hat");
        carried("apple");

        type("wear all");

        assertThat(coat.isWorn()).isTrue();
        assertThat(told).containsExactly("I am now wearing the coat.");
    }

    @Test
    void removeAll_takesOffWhatIsWorn() {
        Item coat = worn("coat");
        Item hat = worn("hat");
        carried("apple");

        type("remove all");

        assertThat(coat.isWorn()).isFalse();
        assertThat(hat.isWorn()).isFalse();
        assertThat(told).hasSize(2).noneMatch(line -> line.contains("apple"));
    }

    @Test
    void thingsInAPlace() {
        GenericContainer chest = new GenericContainer(new DescriptionProvider("chest"), 10, true);
        roomItems.add(chest);
        Item coin = item("coin");
        chest.add(coin);
        respond("empty all", new DoAllAction(DoAllScope.INSIDE, chest, gameContext));
        respond("empty coin", new MoveItemAction(coin, pocket));

        type("empty all");

        assertThat(pocket.getContents()).containsExactly(coin);
    }

    @Test
    void twoCoins_areBothTaken() {
        autoTake();
        Item one = here("coin");
        Item other = here("coin");

        type("take all");

        assertThat(pocket.getContents()).containsExactly(one, other);
        assertThat(told).containsExactly(taken("coin"), taken("coin"));
    }

    @Test
    void theSecondNoun_isLeftOut() {
        autoTake();
        Item lamp = here("lamp");
        Item coin = here("coin");

        type("take all except lamp");

        assertThat(pocket.getContents()).containsExactly(coin);
        assertThat(roomItems.getContents()).containsExactly(lamp);
    }

    @Test
    void theSecondAdjective_tellsLampsApart() {
        autoTake();
        Item plain = here("lamp");
        Item brass = item("brass", "lamp");
        roomItems.add(brass);

        type("take all except brass lamp");

        assertThat(pocket.getContents()).containsExactly(plain);
        assertThat(roomItems.getContents()).containsExactly(brass);
    }

    @Test
    void aSecondAdjectiveThatFitsNothing_leavesNothingOut() {
        autoTake();
        Item blue = here("blue", "coin");

        type("take all except brass coin");

        assertThat(pocket.getContents()).containsExactly(blue);
    }

    @Test
    void aSecondAdjective_leavesOutAThingThatHasNone() {
        autoTake();
        Item lamp = here("lamp");
        here("blue", "lamp");

        type("take all except brass lamp");

        assertThat(roomItems.getContents()).containsExactly(lamp);
    }

    @Test
    void putAllInBag_leavesTheBagOut() {
        GenericContainer bag = bag();
        Item coin = carried("coin");
        respond("put all", doAll(DoAllScope.DROPPABLE));
        respond("put ~", MoveItemAction.typedItemTo(bag, gameContext, allItems));

        type("put all in bag");

        assertThat(bag.getContents()).containsExactly(coin);
        assertThat(pocket.getContents()).containsExactly(bag);
    }

    @Test
    void aResponseForOneThing_applies() {
        autoTake();
        Item ticket = here("ticket");
        Item lamp = here("lamp");
        respond("take ticket", new MessageAction("The bird flies off."));

        type("take all");

        assertThat(told).containsExactly("The bird flies off.", taken("lamp"));
        assertThat(roomItems.getContents()).containsExactly(ticket);
        assertThat(pocket.getContents()).containsExactly(lamp);
    }

    @Test
    void aResponseWithoutAnAdjective_appliesToAThingThatHasOne() {
        autoTake();
        Item ticket = here("old", "ticket");
        Item lamp = here("brass", "lamp");
        respond("take ticket", new MessageAction("The bird flies off."));

        type("take all");

        assertThat(told).containsExactly("The bird flies off.", taken("brass lamp"));
        assertThat(roomItems.getContents()).containsExactly(ticket);
        assertThat(pocket.getContents()).containsExactly(lamp);
    }

    @Test
    void aResponseWithTheThingsAdjective_winsOverOneWithout() {
        here("brass", "lamp");
        respond("take lamp", new MessageAction("any lamp"));
        GenericCommandDescription takeBrassLamp = new GenericCommandDescription("take", "brass", "lamp");
        workflow.addResponse(takeBrassLamp, command(takeBrassLamp, new MessageAction("the brass lamp")));

        type("take all");

        assertThat(told).containsExactly("the brass lamp");
    }

    @Test
    void aSubWorkflowEntryWithoutAnAdjective_appliesToAThingThatHasOne() {
        here("brass", "lamp");
        workflow.addSubWorkflowEntry("take it", words("take lamp"),
                                     command(words("take lamp"), new MessageAction("any lamp")));
        respond("take ~", new CallAction("take it", gameContext));

        type("take all");

        assertThat(told).containsExactly("any lamp");
    }

    @Test
    void anOrderWithoutAnAdjective_appliesToAThingThatHasOne() {
        GenericContainer robot = robot();
        here("brass", "lamp");
        order(robot, "take all", doAll(DoAllScope.HERE));
        order(robot, "take lamp", new MessageAction("any lamp"));

        type("say to robot \"take all\"");

        assertThat(told).hasSize(1).first().asString().contains("any lamp");
    }

    @Test
    void aTypedAdjective_countsAsBefore() {
        here("brass", "lamp");
        respond("take lamp", new MessageAction("any lamp"));

        type("take brass lamp");

        assertThat(told).containsExactly(CANNOT);
    }

    @Test
    void fullHands_endIt() {
        autoTake();
        pocket.setMaxSize(1);
        here("lamp");
        here("coin");
        here("key");

        type("take all");

        assertThat(told).containsExactly(taken("lamp"), HANDS_FULL);
    }

    @Test
    void fullHands_endIt_alsoInsideASubWorkflow() {
        GenericCommandDescription takeAny = words("take ~");
        workflow.addSubWorkflowEntry("take it", takeAny, new GenericCommand(takeAny, new MessageAction("I reach out.")));
        workflow.addSubWorkflowEntry("take it", takeAny,
                                     new GenericCommand(takeAny, new AutoTakeAction(gameContext, allItems)));
        respond("take ~", new CallAction("take it", gameContext));
        pocket.setMaxSize(0);
        here("lamp");
        here("coin");

        type("take all");

        assertThat(told).containsExactly("I reach out.", HANDS_FULL);
    }

    @Test
    void tooHeavy_doesNotEndIt() {
        autoTake();
        pocket.setMaxWeight(5);
        here("anvil").setWeight(50);
        Item coin = here("coin");

        type("take all");

        assertThat(pocket.getContents()).containsExactly(coin);
        assertThat(told).containsExactly("The anvil weighs too much for me.", taken("coin"));
    }

    @Test
    void theSameRefusal_isToldOnce() {
        here("lamp");
        here("coin");
        here("key");

        type("take all");

        assertThat(told).containsExactly(CANNOT);
    }

    @Test
    void theSameRefusal_isToldOnce_alsoFromASubWorkflow() {
        GenericContainer bag = bag();
        bag.setMaxSize(0);
        carried("lamp");
        carried("coin");
        workflow.addSubWorkflowEntry("put it", words("put ~"),
                                     command(words("put ~"),
                                             MoveItemAction.typedItemTo(bag, gameContext, allItems)));
        workflow.addSubWorkflowEntry("outer", words("put ~"),
                                     command(words("put ~"), new CallAction("put it", gameContext)));
        respond("put all", doAll(DoAllScope.DROPPABLE));
        respond("put ~", new CallAction("outer", gameContext));

        type("put all in bag");

        assertThat(bag.getContents()).isEmpty();
        assertThat(told).hasSize(1);
    }

    @Test
    void theSameText_ofASubWorkflowThatWorked_isToldForEachThing() {
        here("coin");
        here("coin");
        workflow.addSubWorkflowEntry("take it", words("take ~"),
                                     command(words("take ~"), new AutoTakeAction(gameContext, allItems)));
        respond("take ~", new CallAction("take it", gameContext));

        type("take all");

        assertThat(told).containsExactly(taken("coin"), taken("coin"));
    }

    @Test
    void aThingMovedMeanwhile_isSkipped() {
        autoTake();
        here("lamp");
        Item coin = here("coin");
        respond("take lamp", new MessageAction("The coin melts."), new DestroyAction(coin, gameContext));

        type("take all");

        assertThat(told).anyMatch(line -> line.contains("The coin melts."))
                        .doesNotContain(taken("coin"), CANNOT);
    }

    @Test
    void breakAndExit_endOnlyOneThing() {
        autoTake();
        here("lamp");
        here("coin");
        Item key = here("key");
        respond("take lamp", new MessageAction("lamp"), new BreakAction());
        respond("take coin", new MessageAction("coin"), new ExitAction());

        type("take all");

        assertThat(told).containsExactly("lamp", "coin", taken("key"));
        assertThat(pocket.getContents()).containsExactly(key);
    }

    @Test
    void nothingToDo() {
        type("take all");

        assertThat(told).containsExactly(NOTHING);
    }

    @Test
    void laterActionsAndCommands_stillRun() {
        respond("empty all", doAll(DoAllScope.HERE), new MessageAction("Done."));
        Location garden = location("garden", new GenericContainer(new DescriptionProvider("garden items"), 10));
        respond("go west", new MovePlayerAction(garden, gameContext, variables));
        respond("west", new MovePlayerAction(garden, gameContext, variables));

        type("empty all and west");

        assertThat(String.join("\n", told)).contains(NOTHING, "Done.");
        assertThat(gameContext.getCurrentLocation()).isSameAs(garden);
    }

    @Test
    void quitHalfWay_keepsTheTexts() {
        autoTake();
        here("lamp");
        here("coin");
        here("key");
        respond("take coin", new MessageAction("It explodes."), new QuitAction());

        GameLoop.CommandOutcome outcome = gameLoop.processCommand("take all");

        assertThat(outcome).isEqualTo(GameLoop.CommandOutcome.QUIT);
        assertThat(told).containsSubsequence(taken("lamp"), "It explodes.", SystemMessageKey.SM14.defaultText())
                        .doesNotContain(taken("key"));
    }

    @Test
    void workflowTwo_runsOnce_andSeesAll() {
        autoTake();
        here("lamp");
        here("coin");
        List<String> nouns = new ArrayList<>();
        workflowTwo(running(() -> nouns.add(gameContext.getCurrentNoun())));

        type("take all");

        assertThat(nouns).containsExactly("all");
        assertThat(variables.getAllAsMap()).containsEntry(VariableProvider.TURNS_VARIABLE_NAME, 1);
    }

    @Test
    void anError_leavesNothingBehind() {
        autoTake();
        here("lamp");
        here("coin");
        respond("take coin", running(() -> {
            throw new IllegalStateException("broken");
        }));
        new TypedWords("take", "", "all", "", "", "", "", List.of()).putInto(gameContext);

        Action doAll = doAll(DoAllScope.HERE);
        assertThatThrownBy(doAll::execute).isInstanceOf(IllegalStateException.class);

        assertThat(gameContext.getCurrentNoun()).isEqualTo("all");
        assertThat(gameContext.getItemInTurn()).isNull();
        assertThat(gameContext.isRunningDoAll()).isFalse();
    }

    @Test
    void doAllInsideDoAll_doesNothing() {
        respond("take ~", doAll(DoAllScope.HERE));
        here("lamp");
        here("coin");

        type("take all");

        assertThat(told).isEmpty();
    }

    @Test
    void fromWorkflowTwo_doesNothing() {
        autoTake();
        Item lamp = here("lamp");
        Item coin = here("coin");
        GenericCommandDescription any = new GenericCommandDescription("");
        workflow.addSubWorkflowEntry("everything", any, new GenericCommand(any, doAll(DoAllScope.HERE)));
        workflowTwo(doAll(DoAllScope.HERE), new CallAction("everything", gameContext));

        type("take lamp");

        assertThat(pocket.getContents()).containsExactly(lamp);
        assertThat(roomItems.getContents()).containsExactly(coin);
        assertThat(told).containsExactly(taken("lamp"));
    }

    @Test
    void throughASubWorkflow_ofAResponse_itRuns() {
        Item lamp = here("lamp");
        workflow.addSubWorkflowEntry("everything", words("empty ~"),
                                     command(words("empty ~"), doAll(DoAllScope.HERE)));
        respond("empty all", new CallAction("everything", gameContext));
        respond("empty ~", new AutoTakeAction(gameContext, allItems));

        type("empty all");

        assertThat(pocket.getContents()).containsExactly(lamp);
        assertThat(told).containsExactly(taken("lamp"));
    }

    @Test
    void aCharacter_takesAll_forItself() {
        GenericContainer robot = robot();
        Item coin = here("coin");
        order(robot, "take all", doAll(DoAllScope.HERE));
        order(robot, "take ~", new AutoTakeAction(gameContext, allItems));
        respond("take ~", new MessageAction("wrong"));

        type("say to robot \"take all\"");

        assertThat(robot.getContents()).containsExactly(coin);
        assertThat(roomItems.getContents()).containsExactly(robot);
        assertThat(told).hasSize(1).first().asString().contains(taken("coin"));
    }

    // --- set-up ---

    private void type(String aLine) {
        gameLoop.processCommand(aLine);
    }

    private Action doAll(DoAllScope aScope) {
        return new DoAllAction(aScope, null, gameContext);
    }

    private void autoTake() {
        respond("take ~", new AutoTakeAction(gameContext, allItems));
    }

    /** A Response for "verb", "verb noun" or "verb ~". A second one for the same words comes after the first. */
    private void respond(String someWords, Action... someActions) {
        GenericCommandDescription words = words(someWords);
        workflow.addResponse(words, command(words, someActions));
    }

    private static void order(Item aCharacter, String someWords, Action anAction) {
        aCharacter.getOrders().addCommand(command(words(someWords), anAction));
    }

    private void workflowTwo(Action... someActions) {
        GenericCommandDescription any = new GenericCommandDescription("");
        workflow.addWorkflowTwoEntry(any, command(any, someActions));
    }

    private static GenericCommandDescription words(String someWords) {
        String[] parts = someWords.split(" ");
        String noun = parts.length == 1 ? "" : parts[1];
        return new GenericCommandDescription(parts[0], "~".equals(noun) ? VocabularyData.WILDCARD_NOUN : noun);
    }

    private static GenericCommand command(GenericCommandDescription someWords, Action... someActions) {
        GenericCommand command = new GenericCommand(someWords, someActions[0]);
        for (int i = 1; i < someActions.length; i++) {
            command.addAction(someActions[i]);
        }
        return command;
    }

    private static Action running(Runnable aRun) {
        return new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                aRun.run();
                return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
            }
        };
    }

    private GenericContainer robot() {
        GenericContainer robot = new GenericContainer(new DescriptionProvider("robot"), 10, true);
        robot.setOrders(new GenericCommandProvider());
        allItems.put(robot.getId(), robot);
        roomItems.add(robot);
        respond("say ~", new SpeakAction(gameContext, allItems));
        return robot;
    }

    private GenericContainer bag() {
        GenericContainer bag = new GenericContainer(new DescriptionProvider("bag"), 10, true);
        allItems.put(bag.getId(), bag);
        pocket.add(bag);
        return bag;
    }

    private Item item(String aNoun) {
        return item("", aNoun);
    }

    private Item item(String anAdjective, String aNoun) {
        Item item = new Item(new DescriptionProvider(anAdjective, aNoun), true);
        allItems.put(item.getId(), item);
        return item;
    }

    private Item here(String aNoun) {
        return in(roomItems, item(aNoun));
    }

    private Item here(String anAdjective, String aNoun) {
        return in(roomItems, item(anAdjective, aNoun));
    }

    private Item carried(String aNoun) {
        return in(pocket, item(aNoun));
    }

    private Item worn(String aNoun) {
        Item item = carried(aNoun);
        item.setIsWearable(true);
        item.setIsWorn(true);
        return item;
    }

    private Item fixedHere(String aNoun) {
        Item item = new Item(new DescriptionProvider(aNoun), false);
        allItems.put(item.getId(), item);
        roomItems.place(item);
        return item;
    }

    private static Item in(Container aContainer, Item anItem) {
        aContainer.add(anItem);
        return anItem;
    }

    private static Location location(String aName, GenericContainer someItems) {
        DescriptionProvider description = new DescriptionProvider(aName);
        description.setShortDescription("the " + aName);
        description.setLongDescription("the " + aName);
        Location location = new Location(description, someItems);
        location.setLight(50);
        return location;
    }

    private static String taken(String aName) {
        return SystemMessageKey.SM36.defaultText().formatted(aName);
    }
}
