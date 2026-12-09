package com.pdg.adventure.server.parser;

import lombok.Data;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.exception.UnresolvedReferenceException;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.vocabulary.Vocabulary;

public class Parser {

    /** Separates sentences like the full stop does ("s, w, s"); unlike that one, authors cannot reword it. */
    private static final String COMMA = ",";

    // Any of these opens a quotation, and the next one closes it: " and the typographic, German and French forms.
    private static final Pattern QUOTED_SPAN = Pattern.compile(
            "[\"\u201C\u201D\u201E\u00AB\u00BB]([^\"\u201C\u201D\u201E\u00AB\u00BB]*)[\"\u201C\u201D\u201E\u00AB\u00BB]?");
    // Stands for a quotation while the rest is tokenized; a control character no player can type.
    private static final String QUOTE_MARKER = "\u0001";
    private static final Pattern QUOTE_TOKEN = Pattern.compile(QUOTE_MARKER + "(\\d+)");

    private final Vocabulary vocabulary;
    private String lastVerb = VocabularyData.EMPTY_STRING;
    private String lastNoun = VocabularyData.EMPTY_STRING;
    private String lastAdjective = VocabularyData.EMPTY_STRING;

    public Parser(Vocabulary aVocabulary) {
        vocabulary = aVocabulary;
    }

    public CommandSequence handle(String anInput) {
        List<GenericCommandDescription> commands = new ArrayList<>();
        SimpleSentence currentSentence = new SimpleSentence();
        boolean currentHasContent = false;

        List<String> quotations = new ArrayList<>();
        String unquoted = takeOutQuotations(anInput, quotations);

        try (Scanner scanner = new Scanner(withSpacedTerminators(unquoted))) {
            while (scanner.hasNext()) {
                String token = scanner.next();
                Matcher quotation = QUOTE_TOKEN.matcher(token);
                if (quotation.matches()) {
                    currentSentence.getQuoted().addAll(parseQuotation(quotations.get(Integer.parseInt(quotation.group(1)))));
                    currentHasContent = true;
                    continue;
                }
                Word resolved = null;
                boolean isSeparator = SystemMessageKey.SM51.defaultText().equals(token) || COMMA.equals(token);

                if (!isSeparator) {
                    Optional<Word> optionalWord = vocabulary.findWord(token);
                    if (optionalWord.isEmpty()) {
                        continue; // don't know this word
                    }
                    Word word = optionalWord.get();
                    resolved = checkIfSynonymHasBeenResolved(word);
                    isSeparator = resolved.getType() == Word.Type.CONJUNCTION;
                }

                if (isSeparator) {
                    // "say to cat, 'get coin'": what is said still belongs to the sentence before the separator
                    if (currentHasContent && !scanner.hasNext(QUOTE_TOKEN)) {
                        commands.add(closeSentence(currentSentence));
                        currentSentence = new SimpleSentence();
                        currentHasContent = false;
                    }
                    continue;
                }

                // resolved is always non-null here: the only way past the isSeparator checks
                // above without a `continue` is through the vocabulary lookup that assigns it.
                populate(currentSentence, resolved);
                currentHasContent = true;
            }
        }

        // A separator (period or conjunction) with nothing after it never opens a trailing
        // segment; but a turn with no separator at all - or with nothing recognisable in it -
        // must still yield exactly one (possibly empty) command, matching the pre-existing
        // single-command contract GameLoop's bare-verb check relies on.
        addFinalSegmentToCommands(currentHasContent, commands, currentSentence);
        return new CommandSequence(commands);
    }

    // Quotations are taken out first, as their full stops, commas and conjunctions must not split the outer sentence.
    private static String takeOutQuotations(String anInput, List<String> someQuotations) {
        Matcher matcher = QUOTED_SPAN.matcher(anInput.replace(QUOTE_MARKER, ""));
        return matcher.replaceAll(span -> {
            someQuotations.add(span.group(1));
            return " " + QUOTE_MARKER + (someQuotations.size() - 1) + " ";
        });
    }

    // A parser of its own: "it" and a left-out verb never reach into or out of a quotation.
    private List<GenericCommandDescription> parseQuotation(String aQuotation) {
        return aQuotation.isBlank() ? List.of() : new Parser(vocabulary).handle(aQuotation).commands();
    }

    private void addFinalSegmentToCommands(final boolean currentHasContent, final List<GenericCommandDescription> commands,
                           final SimpleSentence currentSentence) {
        if (currentHasContent || commands.isEmpty()) {
            commands.add(closeSentence(currentSentence));
        }
    }

    private static @NonNull Word checkIfSynonymHasBeenResolved(final Word word) {
        return word.getSynonym() == null ? word : word.getSynonym();
    }

    // "." and "," are not vocabulary words (they can't be looked up by findWord), so they are split
    // out into tokens of their own here, before the whitespace-based Scanner tokenizing above, rather
    // than being treated as hardcoded command strings like real words would be. Left attached to
    // a word ("s,"), the word would be unknown and silently dropped.
    private static String withSpacedTerminators(String anInput) {
        return anInput.toLowerCase()
                      .replace(SystemMessageKey.SM51.defaultText(), " " + SystemMessageKey.SM51.defaultText() + " ")
                      .replace(COMMA, " " + COMMA + " ");
    }

    private static GenericCommandDescription toDescription(SimpleSentence aSentence) {
        GenericCommandDescription description = new GenericCommandDescription(aSentence.getVerb(), aSentence.getAdjective(), aSentence.getNoun(),
                aSentence.getPreposition(), aSentence.getAdverb(),
                aSentence.getAdjective2(), aSentence.getNoun2());
        description.setQuoted(aSentence.getQuoted());
        return description;
    }

    // Closes one sub-command: infers a missing verb from the last one seen, builds the
    // GenericCommandDescription, then updates the back-reference state from what was actually
    // parsed - regardless of whether GameLoop later succeeds in executing it, since Parser has
    // no visibility into execution outcomes.
    private GenericCommandDescription closeSentence(SimpleSentence aSentence) {
        if (aSentence.getVerb().isEmpty() && !aSentence.getNoun().isEmpty() && !lastVerb.isEmpty()) {
            aSentence.setVerb(lastVerb);
        }
        GenericCommandDescription description = toDescription(aSentence);
        if (!description.getVerb().isEmpty()) {
            lastVerb = description.getVerb();
        }
        if (!description.getNoun().isEmpty()) {
            lastNoun = description.getNoun();
            lastAdjective = description.getAdjective();
        }
        return description;
    }

    private void populate(SimpleSentence aSentence, Word aWord) {
        switch (aWord.getType()) {
            // The first NOUN/ADJECTIVE seen in a sentence fills the primary slot (the one that
            // is part of a command's match key); a second one - e.g. "ancient" and "machine" in
            // "use spanner on ancient machine" - falls through to noun2/adjective2, which are
            // ambient only (checked by Noun2Condition/Adjective2Condition). Whether an ADJECTIVE
            // is "first" is decided by the primary noun slot, not a separate adjective slot, so
            // that "use OLD spanner on ANCIENT machine" still pairs each adjective with the noun
            // it precedes: "old" arrives before "spanner" has filled the primary noun slot, so it
            // becomes the primary adjective; "ancient" arrives after, so it becomes adjective2.
            case NOUN -> {
                if (aSentence.getNoun().isEmpty()) {
                    aSentence.setNoun(aWord.getText());
                } else {
                    aSentence.setNoun2(aWord.getText());
                }
            }
            case VERB -> aSentence.setVerb(aWord.getText());
            case ADJECTIVE -> {
                if (aSentence.getNoun().isEmpty()) {
                    aSentence.setAdjective(aWord.getText());
                } else {
                    aSentence.setAdjective2(aWord.getText());
                }
            }
            case PREPOSITION -> aSentence.setPreposition(aWord.getText());
            case ADVERB -> aSentence.setAdverb(aWord.getText());
            case PRONOUN -> {
                if (lastNoun.isEmpty()) {
                    throw new UnresolvedReferenceException(
                        "I don't know what '" + aWord.getText() + "' refers to.");
                }
                if (aSentence.getNoun().isEmpty()) {
                    aSentence.setNoun(lastNoun);
                    aSentence.setAdjective(lastAdjective);
                } else {
                    aSentence.setNoun2(lastNoun);
                    aSentence.setAdjective2(lastAdjective);
                }
            }
            default -> throw new IllegalArgumentException("Unknown word type " + aWord.getType());
        }
    }
}

@Data
class SimpleSentence {
    private String verb = VocabularyData.EMPTY_STRING;
    private String adjective = VocabularyData.EMPTY_STRING;
    private String noun = VocabularyData.EMPTY_STRING;
    private String preposition = VocabularyData.EMPTY_STRING;
    private String adverb = VocabularyData.EMPTY_STRING;
    private String adjective2 = VocabularyData.EMPTY_STRING;
    private String noun2 = VocabularyData.EMPTY_STRING;
    private final List<GenericCommandDescription> quoted = new ArrayList<>();
}
