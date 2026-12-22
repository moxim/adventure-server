# 13. Tips, gotchas & current limits

A round-up of things worth knowing that don't fit neatly into a single
chapter — some are safety nets working in your favor, some are rough edges
worth planning around.

## Things that protect you

- **Deletes that would break something are refused, not silently allowed.**
  Deleting a location, item, message, picture, variable, or vocabulary word that's
  still referenced elsewhere is blocked, and you're shown exactly what's using
  it — see [Chapter 5](05-locations-and-exits.md#the-locations-list),
  [Chapter 7](07-vocabulary-and-words.md#deleting-a-word),
  [Chapter 10](10-messages.md),
  [Chapter 11](11-pictures.md#the-pictures-list).
- **Every editor warns you before you navigate away with unsaved changes.**
  Wherever the standard [Cancel/Reset/Back/Save bar](05-locations-and-exits.md#the-standard-editor-button-bar)
  applies, and in the Adventure Editor (also its menu buttons), leaving
  prompts for confirmation if you'd lose edits.

## Things to plan around

- **Deleting an exit doesn't check for references:** right-click →
  **Delete** in a location's Exits list asks for confirmation, but unlike
  locations, items, words, messages and pictures it doesn't tell you what
  else still points at the exit, and there is no undo. See
  [Chapter 5](05-locations-and-exits.md#exits).
- **Export and import move the adventure, not its people.** An exported file
  carries all the content, but not who is assigned to the adventure or any
  games players saved, and an import always makes a *new* adventure owned by
  whoever imports it. Importing never overwrites, so it can't be used to
  restore a backup *over* an adventure — import it, then delete or rename the
  old one. See [Chapter 3](03-your-adventures.md#exporting-an-adventure).
- **After you Cancel the "unsaved changes" prompt once, the browser's Back
  button and the drawer links stop reacting** on that screen until you leave
  it another way (the **Back** button of the screen still asks again). This is
  how the underlying framework behaves.
- **Carrying has no weight limit until you set one.** Use an **Ability** action,
  for example in Workflow I. See
  [Appendix A](appendix-a-action-and-condition-reference.md).
- **Workflow II entries print their failure message every turn, not once
  — and run once per command, not once per line.** If an entry's
  precondition is unmet, and that precondition (or the command) is set up to
  say something about it, expect to see that message every turn until the
  condition changes. Also note an entry runs once for *each* command in a
  turn, so `take key and open door` runs every entry twice. If you want
  "only speak up when a specific command is typed," build a Response, not a
  Workflow II entry. See [Chapter 9](09-workflow.md).
- **Workflow I runs on every arrival and on every `look` — not once.**
  If you want something to happen only the first time, guard it yourself with a
  variable. Also, it applies to the whole adventure, so add a **Player At**
  precondition to tie one to a location. See [Chapter 9](09-workflow.md#workflow-i-runs-when-a-location-is-described).
- **A location's picture shows on the first arrival and on every `look`, but
  not on later arrivals.** Arriving again *clears* the picture; to bring it
  back each time, use the **PictureMode** action with **ON** (or, for one
  location, a Workflow I entry with a **Picture** action). A picture
  also stays hidden in a location that's too dark (total light below 10).
  Uploads must be PNG, JPEG or WebP and under 2 MB. See
  [Chapter 11](11-pictures.md).
- **Sounds are mp3 only, at most 6 MB, and may wait for the player's first key press.** Browsers refuse sound until
  the player has done something on the page. Clicking **Run Adventure** counts, so a **Play** in the opening room is
  usually heard at once; after a reload of the page it starts with the player's first key press, click or touch. A
  sound keeps playing when the player moves on — stop it with `Play … 0`. There is no mute button, and sounds are not
  saved with a saved game. See [Chapter 11a](11a-sounds.md).
- **A Workflow *Response* is a fallback, not an override of your own
  commands.** A Response fires only when the typed verb matches it exactly
  *and* nothing in the current location or the player's pocket handles that
  verb. If you give a location or an item a command with the same
  verb/adjective/noun as one of your Responses, the local command wins and
  the Response won't fire there. (Built-ins like `look` / `help` still get
  replaced by a same-verb Response, because nothing local defines them.)
  See [Chapter 9](09-workflow.md).
- **`take all except lamp and coin` still takes the coin.** `and` starts a new command, so only the lamp is left out.
- **A word the game doesn't know is skipped.** In `take xyzzy out of bag` the bag becomes the first noun, so the game
  says *"I can't do that."* See [Chapter 9](09-workflow.md#taking-things-out-of-something).
- **No save/load mid-playtest.** A Test or Run session is one continuous
  sitting; there's nothing to resume later. See
  [Chapter 12](12-testing-and-running.md#what-you-can-type).
- **The item editor only shows where an item starts.** To change it, use
  **Move to…** in an item list. See
  [Chapter 6](06-items.md#moving-an-item).
- **Conditions only combine with AND**, and there's no separate "Not"
  condition type — every condition row has a **Negate** checkbox instead.
  If you need "either/or" logic, build it as separate command-chain
  variants. See [Chapter 8](08-commands-actions-and-conditions.md#preconditions).

## Ownership, in short

- You can only author adventures an **Admin** has assigned to you. There's
  no self-service way to claim one.
- There's no self-service account creation either — an Admin creates your
  login.

## If something still doesn't make sense

This handbook is written against the app's actual current behavior, not
its aspirational design — if a screen genuinely doesn't match what's
described here, the code has likely moved since this was last verified.
Check with whoever maintains your Adventure Builder instance.
