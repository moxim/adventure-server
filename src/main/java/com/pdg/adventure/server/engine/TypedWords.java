package com.pdg.adventure.server.engine;

import java.util.List;

import com.pdg.adventure.server.parser.GenericCommandDescription;
import com.pdg.adventure.server.tangible.Item;

/** The words of one sentence, as the conditions and actions read them from the game context. */
public record TypedWords(String verb, String adjective, String noun, String preposition, String adverb,
                         String adjective2, String noun2, List<GenericCommandDescription> quoted) {

    public static TypedWords of(GameContext aContext) {
        return new TypedWords(aContext.getCurrentVerb(), aContext.getCurrentAdjective(), aContext.getCurrentNoun(),
                              aContext.getCurrentPreposition(), aContext.getCurrentAdverb(),
                              aContext.getCurrentAdjective2(), aContext.getCurrentNoun2(),
                              aContext.getQuotedSentences());
    }

    public static TypedWords of(GenericCommandDescription aSentence) {
        return new TypedWords(aSentence.getVerb(), aSentence.getAdjective(), aSentence.getNoun(),
                              aSentence.getPreposition(), aSentence.getAdverb(), aSentence.getAdjective2(),
                              aSentence.getNoun2(), aSentence.getQuoted());
    }

    /** The same sentence about this item: {@code take all} becomes {@code take brass lamp}. */
    public TypedWords withItem(Item anItem) {
        return new TypedWords(verb, anItem.getAdjective(), anItem.getNoun(), preposition, adverb, adjective2, noun2,
                              quoted);
    }

    public GenericCommandDescription toDescription() {
        GenericCommandDescription result =
                new GenericCommandDescription(verb, adjective, noun, preposition, adverb, adjective2, noun2);
        result.setQuoted(quoted);
        return result;
    }

    public void putInto(GameContext aContext) {
        aContext.setCurrentVerb(verb);
        aContext.setCurrentAdjective(adjective);
        aContext.setCurrentNoun(noun);
        aContext.setCurrentPreposition(preposition);
        aContext.setCurrentAdverb(adverb);
        aContext.setCurrentAdjective2(adjective2);
        aContext.setCurrentNoun2(noun2);
        aContext.setQuotedSentences(quoted);
    }
}
