package com.pdg.adventure.server.engine;

/**
 * How long the game waits for the player before it moves on by itself (PAW's TIME).
 *
 * @param seconds               how long the player may do nothing
 * @param onlyWhileNothingTyped whether the countdown runs only while the input is empty; otherwise every key press
 *                              starts it again, also in the middle of a line
 */
public record InputTimeout(int seconds, boolean onlyWhileNothingTyped) {

    /**
     * The longest timeout, in seconds.
     * TODO: Review needed — the range 0 to 999 is the builder's call; PAW's options 2 and 4 (timeouts on ANYKEY and
     *  "More.") are not offered, as the game has neither.
     */
    public static final int MAX_SECONDS = 999;
}
