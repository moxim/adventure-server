package com.pdg.adventure.server.exception;

import com.pdg.adventure.server.storage.message.SystemMessageKey;

/**
 * The game ends here. The message is the farewell; what the turn said before it quit comes along as
 * {@link #getTextSoFar()}, because nobody returns a result any more: whoever collects texts while running something
 * that can quit has to catch this and throw {@link #after} with its own texts.
 */
public class QuitException extends RuntimeException {

    private final String textSoFar;

    public QuitException() {
        this("");
    }

    /** @param aTextSoFar what was said before the game quit and has not been told yet */
    public QuitException(String aTextSoFar) {
        super(SystemMessageKey.SM14.defaultText());
        textSoFar = aTextSoFar;
    }

    /** What was said before the game quit and still has to be told, ahead of the farewell; may be empty. */
    public String getTextSoFar() {
        return textSoFar;
    }

    /** The same end of the game, with something that was said before it. */
    public QuitException after(String anEarlierText, String aSeparator) {
        if (anEarlierText == null || anEarlierText.isBlank()) {
            return this;
        }
        return new QuitException(textSoFar.isBlank() ? anEarlierText : anEarlierText + aSeparator + textSoFar);
    }
}
