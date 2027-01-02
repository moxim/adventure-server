# Appendix A: Action & Condition reference

Every Action and PreCondition type available in the
[command](08-commands-actions-and-conditions.md) and
[workflow](09-workflow.md) editors, in one place. Add these via the
**Select Action Type** / **Add Condition** dropdowns.

## Actions

Actions are combined into an ordered list on a command and all run, in
order, when that command fires.

| Action | What it does | What you configure |
|--------|----------------|----------------------|
| **Ability** | Sets what the player can carry. Taking an item (AutoTake or Take) is refused — "I can't carry any more things." or "The … weighs too much for me." — when the player already carries that many objects or the item would push the carried weight over the limit. Until an Ability runs the player can carry 666 objects of any weight. **Create** and **Move Item** respect the number of objects but ignore the weight. Items the player already carries stay; the limits are saved with a saved game | Max weight (the sum of the items' weights); max number of objects — both whole numbers from 0 |
| **Add Variable** | Adds the value of the first variable to the second one (*second = second + first*); the first stays as it is | The two variables, chosen from dropdowns |
| **AutoDrop** | Player drops the item named by the noun they typed; refuses if it's worn | Nothing — use it in a Response with the noun `~` |
| **AutoRemove** | Player takes off the worn item named by the noun they typed | Nothing — use it in a Response with the noun `~` |
| **AutoTake** | Player picks up the item named by the noun they typed | Nothing — use it in a Response with the noun `~` |
| **AutoTake2** | Takes the item named by the noun they typed out of one place, PAW's AUTOT: `take coin out of bag`. The item goes to the player or, in **Orders**, to the character. It doesn't check that the place is within reach. See [Chapter 9](09-workflow.md#taking-things-out-of-something) | The place: a location, an item that holds things, or the player's pocket |
| **AutoWear** | Player puts on the carried item named by the noun they typed | Nothing — use it in a Response with the noun `~` |
| **Break** | Stops the rest of this action list — and the rest of the command chain — immediately | Nothing — pair it with a **Message** action if you want it to say something as it stops |
| **Call** | Runs a [sub-workflow](09-workflow.md#sub-workflows), PAW's `PROCESS`, and then carries on with the next action, also when nothing in the table applied. Calls nest 10 deep; an 11th fails with system message 83, *"Sub-workflows call each other too deeply."* | The sub-workflow, picked by its name |
| **ClickMode** | Decides whether the player can [click the picture](11-pictures.md#the-clickmode-action): **ON** accepts clicks, **OFF** (the start value) ignores them. Shows nothing itself | The mode: ON or OFF |
| **Create Item** | Places an item into a location, an item that holds things, or the player's pocket (bringing it into play). The item can be one that is **Not placed** when the game starts. It works whether or not **Can be picked up** is ticked; a full destination refuses the item. An item ticked **Is worn** starts worn only in the pocket. The player is only told ("... appears in the ...") if it appears in the room they are in (and the room is not too dark to see) or in their pocket; what happens inside a chest or bag goes unnoticed | The item; the destination: your pocket, a location or an item that holds things |
| **Decrement Variable** | Subtracts an amount from a named variable | Variable name; amount |
| **Describe** | Prints the description of one fixed item or location | The target |
| **Exit** | Leaves the table being run, PAW's `DONE`: no later action of this command and no further entry runs. In a [sub-workflow](09-workflow.md#call-and-exit) the caller carries on; in Workflow I and II the remaining entries are skipped; in Responses, location and item commands and orders it does what **Break** does | Nothing |
| **Examine** | Prints the long description of the item the player named, carried or here, and lists what is in it if it [can hold things](06-items.md#items-that-hold-things); says "There isn't one of those here." otherwise | Nothing — use it in a Response with your look verb and the noun `~` |
| **Destroy** | Deletes an item from the game permanently. The player is only told if the item was loose in the room they are in (and the room is not too dark to see) or in their pocket; what happens inside a chest or bag goes unnoticed | The item or **The item the player typed (~)** |
| **Do All** | Runs the typed command again for every item that fits, so `take all` becomes `take lamp`, `take coin` and so on. Needs the Responses that handle a single item. The thing named second (`take all except lamp`) is left out. See [Chapter 9](09-workflow.md#commands-for-everything-at-once). Not offered in Workflow I and II | Which things; for "Things in a certain place that can be picked up" also the place |
| **Drop** | Player drops an item at the current location | The item |
| **Increment Variable** | Adds an amount to a named variable | Variable name; amount |
| **Ink** | Everything the game writes from now on is in this colour, also the question for the next input; text already on the screen keeps its own. Shows no text (see [Colours](12-testing-and-running.md#colours)) | A colour: a name, a hex value such as `#1A2B3C`, one from the colour chooser, or **Default** |
| **Inventory** | Lists everything the player carries | Nothing — fully automatic |
| **Light** | Sets an item's light level (lumen), e.g. turning a lamp on or off, and tells the player the new level. A lit item is marked "(lit)" wherever it is listed; its level is shown again only with its long description, e.g. by **Examine** | The item or **The item the player typed (~)**; a lumen value from 0 (dark) to 100 (full brightness) |
| **Load Game** | Without a slot number lists the player's saved games; with one (`load 3`) restores that game and describes the place again | Nothing — use it in a Response with the verb `load` and the noun `~` |
| **Look** | Describes the location the player is in, in full, shows its picture and runs your Workflow I entries | Nothing — use it in a Response with your look verb, not in Workflow I (Look already runs that) |
| **Message** | Prints a message from your [message catalog](10-messages.md) | The message (picked by its summary) |
| **Msg** | Prints a message from your [message catalog](10-messages.md) like **Message**, but does **not** end the line: the text of the next action continues right after it (see below) | The message (picked by its summary) |
| **SystemMsg** | Prints one of the built-in [system messages](10-messages.md), e.g. *15: OK.*, in your adventure's own wording of it, and, like **Msg**, does **not** end the line. Messages that need a name or number filled in (the ones with a `%s`) are not offered | The system message (picked by its number and text) |
| **NewLine** | Ends the line, so the text of the next action starts on a new line. Use it after **Msg**, **SystemMsg** or **Print**; after a **Message**, which ends its line itself, it leaves an empty line. On its own in a command it shows nothing | – |
| **ListAt** | Prints the items in one place, as a list like the one under a room description. It adds no heading: put a **Message** such as *"On the beach lie:"* in front. A place without items shows *"nothing."* (system message 53) | The place: your pocket, or any location |
| **Move Item** | Moves an item into a different container. An item that was worn is no longer worn there | The item, or **The item the player typed (~)**; the destination (a location or the player's pocket) |
| **Move Player** | Moves the player to a location and shows its description | Destination location |
| **Overlay** | Lays a picture over an area of the picture on show, e.g. an open door over the closed one ([details](11-pictures.md#laying-a-picture-over-another-the-overlay-action)). Shows no text; does nothing if no picture is on show or the width or height is 0 | X (column) and Y (row), each 0–19; width and height in cells, at most 20 − X and 20 − Y; the picture |
| **Paper** | Gives the background behind the text and the picture this colour from now on. Text without an Ink of its own becomes black or white, whichever is easier to read. Shows no text (see [Colours](12-testing-and-running.md#colours)) | A colour, as for **Ink** |
| **Picture** | Shows a [picture](11-pictures.md) in the play screen's picture panel until the next move, look or Picture action | The picture |
| **PictureMode** | Sets when a location's default [picture](11-pictures.md#the-picturemode-action) is shown on arrival: **ON** on every arrival, **OFF** never (a Look or a Picture action still shows one), **DEFAULT** on the first arrival only (the start value). Shows nothing itself | The mode: ON, OFF or DEFAULT |
| **Play** | Plays a [sound](11a-sounds.md) the given number of times in a row, starting at once, on top of whatever is already playing; **0** stops every copy of that sound. Shows no text. If the browser refuses sound because the player hasn't done anything on the page yet (after a reload), it starts with the first key press or click | The sound; a number from 0 to 99 |
| **Print** | Prints the value of a variable (just the number, e.g. *14*) and does **not** end the line, so the next text continues right after it (see below) | The variable, chosen from the dropdown |
| **Diagnose Variable** | Prints a variable's name and its current value, e.g. *"VISITED : 14"* | The variable, chosen from the dropdown (`VISITED`, `TURNS` and `PROMPT` are always listed) |
| **Diagnose Variables** | Prints every variable and its current value, one per line, sorted by name: *"TURNS : 3"*, *"VISITED : 14"* | Nothing - fully automatic |
| **Quit** | Ends the game session | Everything the turn said so far, then "Goodbye..." (system message 14) — put a **Message** action before it for a farewell of your own |
| **Random** | Sets a variable to a random whole number from 0 to 99 (both included) | The variable: pick an existing one or type a new name, which creates it (no error for a new name) |
| **Remove** | Takes a worn item off the player | The item |
| **Save Game** | Saves the running game into the slot the player typed (`save 3`), or the first free one; each player has 10 slots per adventure | Nothing — use it in a Response with the verb `save` and the noun `~` |
| **Set Variable** | Sets a named variable to an exact value | Variable name; value |
| **Speak** | Gives what the player put in quotation marks to the item named by the noun, as orders: `say to cat "get coin"`. The character in the same place is addressed, else one the player carries. Each quoted sentence runs that item's **Orders** and is answered in its name: *The cat says: "I now have the coin."* The first order that fails ends the rest | Nothing — use it in a Response such as `say` with the noun `~` |
| **Subtract Variable** | Subtracts the value of the first variable from the second one (*second = second - first*); the first stays as it is | The two variables, chosen from dropdowns |
| **Take** | Player picks up an item into their pocket | The item |
| **Time** | From now on, when the player does nothing for this many seconds, the game says *"Time passes..."* and runs Workflow II again, over and over; **0** switches that off (see [When the player does nothing](09-workflow.md#when-the-player-does-nothing)). Shows no text | Seconds, from 0 to 999; **Only while nothing has been typed** (see below) |
| **Turns** | Tells the player how many turns they have taken: *"You have taken 1 turn."*, *"You have taken 5 turns."* | Nothing — it reads the standard `TURNS` variable (see below); its wording is system messages SM17 to SM20 |
| **Wear** | Player puts on a wearable item | The item |

**Joining texts on one line.** Every text-producing action in a command normally
starts on a new line. **Msg**, **SystemMsg** and **Print** are the exception: they do not end
their line, so the text of the next action follows directly. This lets you build
a sentence from several parts, for example Msg *"You have "*, Print *score*,
Message *" points."* gives *"You have 14 points."*. A **Message** ends the line
after its own text. So if a Msg or Print is followed by an action with a text of
its own, such as **Turns**, the two run together without a line break: finish the
sequence with a **Message** (or put the break into the text). Joining works
inside one command only, not across commands, Workflow entries or turns.

**Add Variable**, **Subtract Variable** and **Print** need variables that already exist;
naming an unknown one shows an error while you test the adventure. The result of an addition
or subtraction is a plain number and is not limited to a range.

**The item the player typed (~)** in **Move Item**, **Destroy** and **Light** is looked for among what the player
carries first, then among what lies in the room. So `give coin` also works with a coin on the floor; add a
**Carried** precondition if it should not. If several different ones are carried, the game asks which one; if they
all lie in the room, it takes the first.

Variable names are chosen from a dropdown, not typed. **Set Variable** and
**Random** are the actions that create a variable: pick an existing name or type
a new one. As soon as you enter the name in one of them, it shows up in the dropdowns of
**Increment Variable**, **Decrement Variable**, **Add Variable**, **Subtract Variable**, **Print**, the **Diagnose** actions and the variable conditions
(**Equals**, **Greater Than**, **Less Than**, **Same**), which accept only
names that are already set somewhere. The engine's own `VISITED`, `TURNS`, `PROMPT`,
`TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY`
variables are always listed. Don't use the last four names for variables of your own: every game starts with them at 0,
whatever start value you gave them. The variable is stored with the adventure when you save the
command, and it stays defined even if you later delete the Set or Random action. A
condition naming a variable that was never defined is flagged as invalid when
you open it.

Variables are your own free-form named counters — use them for anything
that needs to be remembered across turns: a score, a flag ("door_unlocked"),
a counter of attempts, and so on. Nothing pre-declares them; a Set Variable
or Random action creates one.

For a dice roll, use **Random** on a variable such as `dice` and then test it with
**Greater Than** or **Less Than**: *"if dice is greater than 70, the lock opens"*.
Each time the action runs the variable gets a new value from 0 to 99, so the
roll stays the same only until the next Random on that variable.

### The standard variable `TURNS`

`TURNS` is a variable the engine keeps for you, the same idea as the turn
counter of the original Professional Adventure Writer. It starts at 0 whenever
a game starts, and goes up by one for every command the game understands,
whether or not that command then succeeds. Every click on the picture is a
turn too, and so is every timeout (see [Chapter 9](09-workflow.md)). Typed input the game could not make
sense of ("I was not able to understand any of that") is not a turn, and
`take key and open door` is two turns. The command that is being run already
counts, so a **Turns** action in a `turns` Response reports *"You have taken
1 turn."* the first time the player types it.

Use it like any other variable: test it with **Greater Than**, **Less Than**
or **Equals** (to end a timed adventure after 50 turns, say), or change it
with **Set Variable**, **Increment Variable** and **Decrement Variable**.
Loading a saved game restores the turn count it was saved with.

The **Turns** action prints the value using four
[system messages](10-messages.md), so you can reword them under **Manage
System Messages**: SM17 (*"You have taken "*, before the number), SM18
(*" turn"*), SM19 (*"s"*, added unless the number is exactly 1) and SM20
(*"."*). The spaces in SM17 and SM18 matter: keep them if you change the
wording.

### The standard variable `PROMPT`

`PROMPT` decides which question the game asks when it waits for the player
(see [System messages](10-messages.md)). It starts at 0 whenever a game starts,
which leaves the choice to chance. Set it with **Set Variable** to pick one:

| `PROMPT` | The game asks |
|----------|----------------|
| 0, 1 or below | A random one of the four (the default) |
| 2 | *"What now?"* (system message 2) |
| 3 | *"What next?"* (system message 3) |
| 4 | *"What should I do now?"* (system message 4) |
| 5 | *"What should I do next?"* (system message 5) |
| 6 and above | Starts over: 6 is message 2, 7 is message 3, 8 is message 4, 9 is message 5, 10 is message 2 again, and so on |

The change takes effect with the next question, so a Workflow II entry that sets `PROMPT`
changes the question of the very turn it runs in. Set it back to 0 to return to
chance.

### The standard variables `TIMEOUT_SECONDS` and `TIMEOUT_START_ONLY`

The **Time** action keeps its two settings in these variables. Both start at 0
whenever a game starts, so don't give a variable of your own one of these names:
its value would be overwritten.

| Variable | Meaning |
|----------|---------|
| `TIMEOUT_SECONDS` | How long the player may do nothing. 0 or below: no timeout. Above 999 counts as 999 |
| `TIMEOUT_START_ONLY` | 0: every key press starts the countdown again. Any other value: the countdown runs only while nothing has been typed |

You can read and change them like any variable. A saved game stores them, so
loading it restores the timeout it was saved with.

## PreConditions

Preconditions gate a command or command variant — all of them must pass
(they're combined with AND) for the command to fire. Any condition can be
flipped with the **Negate** checkbox on its row.

| Condition | What it checks | What you configure |
|-----------|------------------|----------------------|
| **Adjective 2** | The player typed a specific *second* adjective | The adjective, picked from your vocabulary |
| **Adverb** | The player typed a specific adverb | The adverb, picked from your vocabulary |
| **Carried** | The item is in the player's inventory | The item or **The item the player typed (~)** |
| **Chance** | A random roll succeeds | A chance percentage (1–100) |
| **Clicked** | The player clicked in an area of the picture (only offered in Workflow II and sub-workflows) | X0 and Y0 (first column and row), X1 and Y1 (last column and row), each 0–19 and included; the last not before the first |
| **Equals** | A variable equals a value | Variable name; value |
| **Greater Than** | A variable is greater than a value | Variable name; value |
| **Here** | The item is at the player's current location | The item or **The item the player typed (~)** |
| **Item At** | An item is at a given location | The item; the location |
| **Lower Than** | A variable is less than a value | Variable name; value |
| **Noun 2** | The player typed a specific *second* noun | The noun, picked from your vocabulary |
| **Player At** | The player is at a given location | The location |
| **Preposition** | The player typed a specific preposition | The preposition, picked from your vocabulary |
| **Same** | Two variables hold equal values | Two variable names |
| **Timeout** | Workflow II is running because the player did nothing in time (only offered in Workflow II and sub-workflows) | Nothing |
| **Worn** | The item is carried and currently worn | The item or **The item the player typed (~)** |

**Chance** is worth calling out for design: it re-rolls every time the
command is attempted, so a 20% chance condition doesn't mean "one in five
players" — it means "roughly one in five *attempts*," which matters if a
player can just try again.

**Clicked** is the mouse as a second input. The picture in the running game is divided into a
20 × 20 grid, like the world map: columns **X** from 0 at the left to 19 at the right, rows **Y** from
0 at the top to 19 at the bottom. The area goes from the cell X0, Y0 to the cell X1, Y1, both included;
for a single cell both are the same (`Clicked 3, 4, 3, 4`). A Workflow II entry with `Clicked 3, 4, 5, 8` and, say, a Move Player action
takes the player through the door that the picture shows in that area. It is offered only when
you edit a Workflow II entry or a sub-workflow entry (see [Chapter 9](09-workflow.md)), because only
Workflow II, and the tables it calls, run on a click. A game starts with clicks switched off, so it needs a
**ClickMode** action with ON first.

**Preposition / Adverb / Noun 2 / Adjective 2** check parts of the typed
command beyond the command editor's own Verb/Adjective/Noun pickers — they
let one command variant tell "switch lamp on" apart from "switch lamp off",
or "use spanner on ancient machine" apart from "use spanner on rusty
engine", without needing a separate word in the vocabulary for every
combination. A mismatch fails silently (no message of its own), so pair
these with the ordinary Command Chain pattern: a variant with the matching
Preposition/Adverb/Noun 2/Adjective 2 condition higher in the chain, ending
in a **Break**, and a catch-all variant beneath it.

Each of them asks for one particular word, and its synonyms count as that word:
if `apparatus` is a synonym of `machine`, **Noun 2** `machine` is true for `use
spanner on machine` and for `use spanner on apparatus`.

## See also

- [Chapter 8: Commands, Actions & Conditions](08-commands-actions-and-conditions.md)
  for how these combine into a command, and what the Command Chain does.
- [Chapter 9: Workflow](09-workflow.md) for using these outside a specific
  location.
