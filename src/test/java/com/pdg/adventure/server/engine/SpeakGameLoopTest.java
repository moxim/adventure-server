package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.server.action.InkAction;
import com.pdg.adventure.server.exception.QuitException;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.action.*;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.*;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.support.Variable;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.vocabulary.Vocabulary;

/** Telling a character what to do: {@code say to cat "get coin"}. */
class SpeakGameLoopTest {

    private final StringBuilder told = new StringBuilder();
    private final Map<String, Item> allItems = new HashMap<>();
    private final VariableProvider variables = new VariableProvider();
    private GameContext gameContext;
    private Workflow workflow;
    private GameLoop gameLoop;
    private GenericContainer pocket;
    private GenericContainer roomItems;
    private GenericContainer cat;
    private Item coin;

    @BeforeEach
    void setUp() {
        gameContext = new GameContext();
        gameContext.setOutputSink(line -> told.append(line).append('\n'));
        pocket = new GenericContainer(new DescriptionProvider("pocket"), 10);
        gameContext.setPocket(pocket);
        roomItems = new GenericContainer(new DescriptionProvider("room items"), 10);
        gameContext.setCurrentLocation(new Location(new DescriptionProvider("throne", "room"), roomItems));

        cat = character("black", "cat");
        roomItems.add(cat);
        coin = new Item(new DescriptionProvider("coin"), true);
        roomItems.add(coin);
        allItems.put(coin.getId(), coin);

        Vocabulary vocabulary = new Vocabulary();
        for (String verb : List.of("say", "get", "drop", "inventory", "give", "dance", "chat", "wave",
                                  "jump")) {
            vocabulary.createNewWord(verb, Word.Type.VERB);
        }
        for (String noun : List.of("cat", "coin", "anvil", "rock", "dog")) {
            vocabulary.createNewWord(noun, Word.Type.NOUN);
        }
        vocabulary.createNewWord("black", Word.Type.ADJECTIVE);
        vocabulary.createNewWord("white", Word.Type.ADJECTIVE);
        vocabulary.createNewWord("to", Word.Type.PREPOSITION);
        vocabulary.createNewWord("and", Word.Type.CONJUNCTION);

        workflow = gameContext.setUpWorkflows();
        GenericCommandDescription say = new GenericCommandDescription("say", "", VocabularyData.WILDCARD_NOUN);
        workflow.addResponse(say, new GenericCommand(say, new SpeakAction(gameContext, allItems)));

        gameLoop = new GameLoop(new Parser(vocabulary), gameContext, variables);
    }

    @Test
    void anOrder_isCarriedOutByTheCharacter_andAnsweredInItsName() {
        type("say to cat \"get coin\"");

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(told.toString()).contains("The black cat says: \"I now have the coin.\"");
    }

    @Test
    void whatTheCharacterHolds_canBeHandedOver() {
        type("say to cat \"get coin\"");

        type("say to cat \"give coin\"");

        assertThat(pocket.getContents()).containsExactly(coin);
        assertThat(cat.getContents()).isEmpty();
    }

    @Test
    void ordersNameThingsOfTheirOwn_whileTheCharacterIsTheItemInTurn() {
        gameContext.setItemInTurn(cat);

        type("say to cat \"get coin\"");

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(gameContext.getItemInTurn()).isSameAs(cat);
    }

    @Test
    void severalOrders_areCarriedOutOneAfterTheOther() {
        type("say to cat \"get coin and inventory and drop coin\"");

        assertThat(told.toString()).contains("I have with me:", "coin");
        assertThat(roomItems.getContents()).contains(coin);
    }

    @Test
    void theFirstOrderThatFails_endsTheOrders() {
        roomItems.remove(coin);
        cat.add(coin);

        type("say to cat \"get anvil and drop coin\"");

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(told.toString()).contains("The black cat says: \"I can't do that.\"");
    }

    @Test
    void anOrderTheCharacterDoesNotKnow_isRefused() {
        type("say to cat \"dance\"");

        assertThat(told.toString()).contains("The black cat says: \"I can't do that.\"");
    }

    @Test
    void wordsNobodyKnows_areNotUnderstood() {
        type("say to cat \"abracadabra\"");

        assertThat(told.toString())
                .contains("The black cat says: \"" + SystemMessageKey.SM6.defaultText() + "\"");
    }

    @Test
    void sayingNothing_asksWhat() {
        type("say to cat");

        assertThat(told.toString()).contains("Say what?");
    }

    @Test
    void namingNobody_asksWhom() {
        type("say \"get coin\"");

        assertThat(told.toString()).contains("Whom should I talk to?");
        assertThat(roomItems.getContents()).contains(coin);
    }

    @Test
    void twoDifferentCatsInTheRoom_askWhich() {
        roomItems.add(character("white", "cat"));

        type("say to cat \"get coin\"");

        assertThat(told.toString()).contains("Which cat do you mean?");
        assertThat(roomItems.getContents()).contains(coin);
    }

    @Test
    void somethingWithoutOrders_doesNothing() {
        Item rock = new Item(new DescriptionProvider("rock"), true);
        roomItems.add(rock);
        allItems.put(rock.getId(), rock);

        type("say to rock \"get coin\"");

        assertThat(told.toString()).contains("Nothing happens.");
    }

    @Test
    void aKnownThingThatIsNotHere_isNotHere() {
        Item dog = new Item(new DescriptionProvider("dog"), true);
        allItems.put(dog.getId(), dog);

        type("say to dog \"get coin\"");

        assertThat(told.toString()).contains(SystemMessageKey.SM26.defaultText());
    }

    @Test
    void aWordThatIsNoThing_cannotBeSpokenTo() {
        type("say to anvil \"get coin\"");

        assertThat(told.toString()).contains(SystemMessageKey.SM8.defaultText());
        assertThat(roomItems.getContents()).contains(coin);
    }

    @Test
    void theCatInTheRoom_isPreferredOverTheCarriedOne() {
        GenericContainer carried = character("white", "cat");
        pocket.add(carried);

        type("say to cat \"get coin\"");

        assertThat(cat.getContents()).containsExactly(coin);
        assertThat(carried.getContents()).isEmpty();
    }

    @Test
    void withNoCatInTheRoom_theCarriedOneAnswers() {
        roomItems.remove(cat);
        pocket.add(cat);

        type("say to cat \"get coin\"");

        assertThat(cat.getContents()).containsExactly(coin);
    }

    @Test
    void theAdjective_picksTheCat() {
        GenericContainer carried = character("white", "cat");
        pocket.add(carried);

        type("say to white cat \"get coin\"");

        assertThat(carried.getContents()).containsExactly(coin);
    }

    @Test
    void aLineWithTwoOrders_isOneTurn() {
        int before = turns();

        type("say to cat \"get coin and drop coin\"");

        assertThat(turns()).isEqualTo(before + 1);
    }

    @Test
    void afterwards_thePlayerIsTheActorAgain_andTheTypedWordsAreBack() {
        List<String> seen = new ArrayList<>();
        GenericCommandDescription any = new GenericCommandDescription("*");
        workflow.addWorkflowTwoEntry(any, new GenericCommand(any, new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                seen.add(gameContext.getCurrentVerb() + " " + gameContext.getCurrentNoun() + " "
                         + gameContext.getCurrentPreposition() + " " + gameContext.getQuotedSentences().size() + " "
                         + gameContext.getActor());
                return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
            }
        }));

        type("say to cat \"get coin\"");

        assertThat(seen).containsExactly("say cat to 1 null");
    }

    @Test
    void anOrderThatSpeaks_findsNothingToSay() {
        order(cat, new GenericCommandDescription("chat"), new SpeakAction(gameContext, allItems));

        type("say to cat \"chat\"");

        assertThat(told.toString()).contains("The black cat says: \"Say what?\"");
    }

    @Test
    void anOrderThatSaysNothing_addsNothing() {
        order(cat, new GenericCommandDescription("dance"), new MessageAction(""));

        type("say to cat \"dance\"");

        assertThat(told.toString()).doesNotContain("says:");
    }

    @Test
    void anOrderMatchesItsWords_alsoWhenSpeakRunsFromWorkflowTwo() {
        GenericCommandDescription wave = new GenericCommandDescription("wave");
        GenericCommandDescription jump = new GenericCommandDescription("jump");
        workflow.addSubWorkflowEntry("tricks", wave, new GenericCommand(wave, new MessageAction("waves")));
        workflow.addSubWorkflowEntry("tricks", jump, new GenericCommand(jump, new MessageAction("jumps")));
        order(cat, wave, new CallAction("tricks", gameContext));
        GenericCommandDescription any = new GenericCommandDescription("*");
        workflow.addWorkflowTwoEntry(any, new GenericCommand(any, new SpeakAction(gameContext, allItems)));

        // "chat" has no Response, so only the Workflow II entry speaks
        type("chat to cat \"wave\"");

        assertThat(told.toString()).contains("waves").doesNotContain("jumps");
    }

    private int turns() {
        return variables.get(VariableProvider.TURNS_VARIABLE_NAME).map(Variable::value).orElse(0);
    }

    private void type(String aLine) {
        gameLoop.processCommand(aLine);
    }

    private GenericContainer character(String anAdjective, String aNoun) {
        GenericContainer character = new GenericContainer(new DescriptionProvider(anAdjective, aNoun), 10, true);
        allItems.put(character.getId(), character);
        character.setOrders(new GenericCommandProvider());
        order(character, new GenericCommandDescription("get", "", VocabularyData.WILDCARD_NOUN),
              new AutoTakeAction(gameContext, allItems));
        order(character, new GenericCommandDescription("drop", "", VocabularyData.WILDCARD_NOUN),
              new AutoDropAction(gameContext, allItems));
        order(character, new GenericCommandDescription("inventory"),
              new InventoryAction(new ContainerSupplier(gameContext::getActorContainer)));
        order(character, new GenericCommandDescription("give", "coin"), new Action() {
            @Override
            public ExecutionResult execute() {
                return new MoveItemAction(coin, pocket).execute();
            }

            @Override
            public String getActionName() {
                return "give";
            }
        });
        return character;
    }

    private static void order(Item aCharacter, GenericCommandDescription aDescription, Action anAction) {
        aCharacter.getOrders().addCommand(new GenericCommand(aDescription, anAction));
    }

    @Test
    void theWholeFrameOfAReply_canBeReworded() {
        try (var _ = SystemMessageKey.bindOverrides(Map.of(SystemMessageKey.SM78.id(), "%1$s answers: %2$s"))) {
            type("say to cat \"get coin\"");
        }

        assertThat(told.toString()).contains("Black cat answers: I now have the coin.").doesNotContain("The black");
    }

    @Test
    void workflowOne_areThePlayers_evenWhenAnOrderBringsThemAbout() {
        List<Object> actors = new ArrayList<>();
        GenericCommandDescription arrival = new GenericCommandDescription("arrival");
        workflow.addWorkflowOneEntry(arrival, new GenericCommand(arrival, new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                actors.add(gameContext.getActor());
                return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
            }
        }));
        GenericCommandDescription dance = new GenericCommandDescription("dance");
        // what Look and Move Player do, followed by an action that still belongs to the order
        order(cat, dance, new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                gameContext.runWorkflowOne();
                actors.add(gameContext.getActor());
                return new CommandExecutionResult(ExecutionResult.State.SUCCESS);
            }
        });

        type("say to cat \"dance\"");

        assertThat(actors).containsExactly(null, cat);
    }

    @Test
    void anOrderThatOnlySetsTheInk_isNotFramed() {
        GameColour red = new GameColour("#FF0000");
        order(cat, new GenericCommandDescription("dance"), new InkAction(red, gameContext));

        type("say to cat \"dance\"");

        assertThat(FontMarkup.strip(told.toString())).isBlank();
        assertThat(FontMarkup.inkAfter(told.toString(), null)).isEqualTo(red);
        assertThat(gameContext.getInk()).isEqualTo(red);
    }

    @Test
    void anInkBeforeAQuitInAnOrder_isNotFramedEither() {
        GenericCommandDescription dance = new GenericCommandDescription("dance");
        GenericCommand command = new GenericCommand(dance, new InkAction(new GameColour("#FF0000"), gameContext));
        command.addAction(new AbstractAction() {
            @Override
            public ExecutionResult execute() {
                throw new QuitException();
            }
        });
        cat.getOrders().addCommand(command);

        type("say to cat \"dance\"");

        assertThat(FontMarkup.strip(told.toString())).doesNotContain("says");
    }

    private List<FontMarkup.Segment> dancing(Action... someActions) {
        GenericCommand command = new GenericCommand(new GenericCommandDescription("dance"));
        List.of(someActions).forEach(command::addAction);
        cat.getOrders().addCommand(command);
        type("say to cat \"dance\"");
        return FontMarkup.split(told.toString().stripTrailing());
    }

    @Test
    void aReplyInAnInkOfItsOwn_isColouredWithItsFrame() {
        GameColour red = new GameColour("#FF0000");

        assertThat(dancing(new InkAction(red, gameContext), new MessageAction("I obey.")))
                .containsExactly(new FontMarkup.Segment("The black cat says: \"I obey.\"", AdventureFont.DEFAULT, red));
    }

    @Test
    void anInkTakenBackAfterTheReply_doesNotTearTheFrame() {
        GameColour red = new GameColour("#FF0000");

        assertThat(dancing(new InkAction(red, gameContext), new MessageAction("I obey."),
                           new InkAction(null, gameContext)))
                .containsExactly(new FontMarkup.Segment("The black cat says: \"I obey.\"" + System.lineSeparator(), AdventureFont.DEFAULT, red));
        assertThat(FontMarkup.inkAfter(told.toString(), red)).isNull();
    }
}
