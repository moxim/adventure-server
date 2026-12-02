package com.pdg.adventure.view.adventure;

import java.io.Serializable;

import com.pdg.adventure.server.engine.InputTimeout;

/**
 * The countdown of a TIME action, run in the browser: the play screen arms it after each turn, and when the player did
 * nothing for that long the message input fires {@value #EVENT} carrying the token it was armed with. The view drops a
 * token that is no longer current, e.g. a timeout that crossed with a click on the picture.
 * <p>
 * While the countdown runs, a key press or a change of the text starts it again; with "only while nothing has been
 * typed" it does not run while the input holds text. Submitting a line stops it until it is armed again, and so does
 * the timeout itself.
 */
final class InputTimer {

    /** The DOM event the message input fires when the time is up; its detail is the token. */
    static final String EVENT = "ab-timeout";

    /** Runs a script on the message input; the parameters are referred to as $0, $1, ... */
    @FunctionalInterface
    interface Browser {
        void execute(String aScript, Serializable... someParameters);
    }

    // "this" is the message input. $0 seconds (0 = off), $1 only while nothing typed, $2 token, $3 event name.
    // The page has one visibility listener, which looks the inputs up when it fires. It is added outside the function
    // that sets up an input: a closure created in there would keep that input from being garbage collected.
    private static final String SCRIPT = """
            if (!document._abVisibility) {
              document._abVisibility = () => document.querySelectorAll('vaadin-message-input')
                  .forEach((each) => each._abTimer?.restart());
              document.addEventListener('visibilitychange', document._abVisibility);
            }
            ((input) => {
              let timer = input._abTimer;
              if (!timer) {
                timer = input._abTimer = { handle: null, waiting: false };
                timer.stop = () => { clearTimeout(timer.handle); timer.handle = null; };
                timer.restart = () => {
                  timer.stop();
                  if (timer.waiting || timer.seconds <= 0 || !input.isConnected || document.hidden) return;
                  if (timer.startOnly && input.value) return;
                  const token = timer.token;
                  timer.handle = setTimeout(() => {
                    if (!input.isConnected || input.disabled) return;
                    timer.waiting = true;
                    input.dispatchEvent(new CustomEvent($3, { detail: token }));
                  }, timer.seconds * 1000);
                };
                // deferred, so that value already holds the key just typed
                const activity = () => setTimeout(timer.restart);
                input.addEventListener('input', activity);
                input.addEventListener('keydown', activity);
                input.addEventListener('submit', () => { timer.waiting = true; timer.stop(); });
              }
              timer.seconds = $0; timer.startOnly = $1; timer.token = $2;
              timer.waiting = false;
              timer.restart();
            })(this);
            """;

    private final Browser browser;
    private boolean armed;

    InputTimer(Browser aBrowser) {
        browser = aBrowser;
    }

    /** Starts the countdown anew with these settings. */
    void arm(InputTimeout aTimeout, int aToken) {
        armed = true;
        browser.execute(SCRIPT, aTimeout.seconds(), aTimeout.onlyWhileNothingTyped(), aToken, EVENT);
    }

    /** Stops the countdown until it is armed again. The browser hears of it only if there is a countdown to stop. */
    void disarm(int aToken) {
        if (armed) {
            armed = false;
            browser.execute(SCRIPT, 0, false, aToken, EVENT);
        }
    }

    /** Whether the last call armed the countdown; the browser may since have stopped it on its own. */
    boolean isArmed() {
        return armed;
    }
}
