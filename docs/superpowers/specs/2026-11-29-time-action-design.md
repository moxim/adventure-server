# TIME action and TIMEOUT condition — design

Status: draft for approval (2026-11-29). Nothing is built yet.

## Intent

Today the game only moves when the player types or clicks. PAW's `TIME` lets it also move when the player does
nothing: after a set time the Processes run again. This feature adds that as a **Time** action, and a **Timeout**
condition so a Process can tell such a run from a normal turn.

## Behaviour (decided with the product owner)

- **Time** has two arguments: the duration in **seconds**, and the checkbox **Only while nothing has been typed**
  (PAW's option 1).
- **Timeout** is a condition without arguments.
- PAW's options 2 and 4 are not offered: the game has no ANYKEY action and no "More." prompt.

## Behaviour (following PAW)

- When the time is up the game tells system message 35 ("Time passes..."), runs the Processes (not Responses, not
  location or item commands), and asks its usual question again.
- A timeout is a turn: `TURNS` goes up by one before Workflow II runs (decided 2027-01-02; first built without, as in PAW).
- Timeout is true only during the Processes run caused by a timeout.
- Duration 0 switches the timeout off; every game starts with it off. It stays on until another Time action changes it.
- Checkbox off: every key press in the input box starts the countdown again, so it can end in the middle of a line.
  The half-typed text stays.
- Checkbox on: the countdown runs only while the input box is empty.

## Builder's calls (check these)

| # | Call |
|---|------|
| 1 | Duration is a whole number from 0 to 999. |
| 2 | The checkbox is off in a new action. |
| 3 | The settings are two variables, `TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY` (1 = checked, 0 = not), like `PROMPT`: saved with the game, readable and settable by authors. An authored variable of the same name is reset at game start. |
| 4 | With the checkbox on, clearing the box again starts a new countdown. |
| 5 | The countdown pauses while the browser tab is hidden and starts afresh when it is shown. |
| 6 | If a timeout run ends in an error, the countdown stays off until the player's next input. |
| 7 | Timeout is offered only for Processes, like Clicked. |
| 8 | A value set by hand (Set Variable): 0 or less is off, above 999 counts as 999. A Time action with a missing or out-of-range duration changes nothing. |
| 9 | Time counts as an action that changes the game (not "informational only"), like Set Variable. |
| 10 | The countdown repeats, as in PAW: every N seconds of waiting brings "Time passes...", the Processes' texts and a new question, until `Time 0` or game over. A visible, idle tab keeps adding to the text and sending requests; there is no limit. |

## Goals, non-goals, anti-goals

- **Goal:** an author can write "after 20 seconds of waiting, the troll grows impatient".
- **Non-goals:** ANYKEY, PAUSE, "More.", INPUT options, a visible countdown.
- **Anti-goals:** a change for adventures that never use Time; a timeout that reaches the game after the player
  already sent a line; messages piling up in a hidden tab.

## Constraints

- Nothing runs on the server without a request: no `@Push`, no poll interval, and the engine beans need a bound
  `VaadinSession`.
- Safari is the owner's browser; automated browser checks only cover Chromium.

## Approaches

1. **Timer in the browser (chosen).** The page counts down and sends an event, as a picture click does. No new server
   threads; key presses restart the timer without server traffic. The script is not covered by Java tests.
2. **Server scheduler with `@Push`.** Testable in Java, but needs push for the whole application, session locking from
   background threads, and still a browser listener for key presses.
3. **Poll interval.** Simple, but constant requests and coarse timing, and the same key press problem.

## Left to the builder

Helper texts beyond those in the plan, test setup, documentation wording.
