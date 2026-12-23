package com.pdg.adventure.server.action;

import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.CommandDispatcher;
import com.pdg.adventure.server.engine.FontMarkup;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.TypedWords;
import com.pdg.adventure.server.exception.QuitException;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.tangible.Item;

/**
 * Speak: gives what the player said in quotation marks to the item named by the typed noun, as orders. Each quoted
 * sentence is looked up in that item's Orders and run with the item as the actor, and what it answers is framed as the
 * item's words. Meant for a Response such as "SAY ~".
 */
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SpeakAction extends AbstractNounItemAction {

    private final transient CommandDispatcher dispatcher;

    public SpeakAction(GameContext aGameContext, Map<String, Item> anAllItems) {
        super(aGameContext, anAllItems);
        dispatcher = new CommandDispatcher(aGameContext);
    }

    @Override
    public ExecutionResult execute() {
        List<GenericCommandDescription> orders = gameContext().getQuotedSentences();
        if (orders.isEmpty()) {
            return failure(SystemMessageKey.SM79.defaultText());
        }
        if (!hasNoun()) {
            return failure(SystemMessageKey.SM80.defaultText());
        }
        if (actorCannotHandleItems()) {
            return failure(SystemMessageKey.SM8.defaultText());
        }
        // TODO: Review needed — only the character's own carry limits are checked, so a character the player carries
        //  can take things that put the player over their own limit.
        // someone in the same place first, then someone carried along
        Resolution here = resolve(here(), pocket(), Item::hasOrders);
        Resolution addressee = isAnswering(here) ? here : resolve(pocket(), here(), Item::hasOrders);
        if (addressee.kind() == Kind.AMBIGUOUS) {
            return failure(SystemMessageKey.SM81.defaultText().formatted(noun()));
        }
        if (addressee.kind() == Kind.FOUND) {
            return give(orders, addressee.item());
        }
        if (here.kind() == Kind.UNSUITABLE || addressee.kind() == Kind.UNSUITABLE) {
            return failure(SystemMessageKey.SM82.defaultText());
        }
        return failure(isKnownObject() ? SystemMessageKey.SM26.defaultText() : SystemMessageKey.SM8.defaultText());
    }

    private static boolean isAnswering(Resolution aResolution) {
        return aResolution.kind() == Kind.FOUND || aResolution.kind() == Kind.AMBIGUOUS;
    }

    private ExecutionResult give(List<GenericCommandDescription> someOrders, Item aCharacter) {
        GameContext context = gameContext();
        TypedWords typed = TypedWords.of(context);
        Item actor = context.getActor();
        Item itemInTurn = context.getItemInTurn();
        List<String> replies = new ArrayList<>();
        boolean allDone = true;
        try {
            for (GenericCommandDescription order : someOrders) {
                TypedWords.of(order).putInto(context);
                context.setActor(aCharacter);
                context.setItemInTurn(null); // the order names things of its own
                // an order picks its entries by its words, even when Workflow I or II is what makes the character speak
                ExecutionResult result;
                try {
                    result = context.whileMatchingWords(() -> carryOut(order));
                } catch (QuitException quit) {
                    if (!quit.getTextSoFar().isBlank()) {
                        replies.add(framed(aCharacter, quit.getTextSoFar()));
                    }
                    throw new QuitException(String.join(System.lineSeparator(), replies));
                }
                String reply = result.getResultMessage();
                if (reply != null && !reply.isBlank()) {
                    replies.add(framed(aCharacter, reply));
                }
                if (result.getExecutionState() != ExecutionResult.State.SUCCESS) {
                    allDone = false;
                    break;
                }
            }
        } finally {
            // Workflow II runs after this command and must see what the player typed, and the player as the actor
            typed.putInto(context);
            context.setActor(actor);
            context.setItemInTurn(itemInTurn);
        }
        return new CommandExecutionResult(allDone ? ExecutionResult.State.SUCCESS : ExecutionResult.State.FAILURE,
                                          String.join(System.lineSeparator(), replies));
    }

    private ExecutionResult carryOut(GenericCommandDescription anOrder) {
        // TODO: Review needed — words nobody knows leave an empty sentence, answered with SM6 ("not able to
        //  understand"); a known verb without an order is answered with SM8. The design names only SM8.
        if (anOrder.getVerb().isEmpty()) {
            return failure(SystemMessageKey.SM6.defaultText());
        }
        return dispatcher.dispatch(anOrder);
    }

    // A reply without visible text (an order that only sets the ink) is passed on as it is: the character said nothing.
    // The frame is written in the ink the reply begins with.
    private static String framed(Item aCharacter, String aReply) {
        return FontMarkup.strip(aReply).isBlank()
               ? aReply
               : FontMarkup.frameInside(aReply, words -> saying(aCharacter, words));
    }

    // The article is part of the message, so an author can reword all of it; whatever comes first is capitalised.
    private static String saying(Item aCharacter, String someWords) {
        String line = SystemMessageKey.SM78.defaultText()
                                            .formatted(aCharacter.getStrippedBasicDescription(), someWords);
        return line.isEmpty() ? line : Character.toUpperCase(line.charAt(0)) + line.substring(1);
    }
}
