# 10. Messages

A **Message** is a reusable piece of text with a short summary, printed by a
**Message** action wherever you pick it. Useful for anything
you'll want to say more than once, or want to tweak in one place later
(flavor text, recurring hints, an ending).

**Messages** on the Adventure Editor opens the list: **Create
Message**, **Back**, and a running **Total messages: N** count on the
left; a search field (filters by summary or text) and the grid on the right,
with columns **Summary**, **Message Text**, **Length**, and **Used**
(how many commands reference it).

Right-click a row for a small menu: a preview of the full message text,
then **Edit**, **Find Usage**, **Duplicate**, and **Delete**. Deleting a
message that's still referenced is refused — Adventure Builder tells you
how many places still use it, so clean those up first.

## The message editor

| Field | Notes |
|-------|-------|
| **Summary** | A short note on what the message says, in your own words. It is only a label to help you find the message in lists and in the Message action's drop-down: it doesn't have to be unique, and changing it later never breaks anything that uses the message. |
| **Message Text** | The body. |
| **Message Font** | The font this message is shown in when the adventure runs — for example a typewriter font for the note on the table. *Same as adventure* (the default) uses the adventure's own [Run Font](04-the-adventure-editor.md#the-fields). Each entry in the list is drawn in its own font. |
| **Preview** | A live preview of the text as you type it, in the font a player will see: the message's own font, or the adventure's Run Font for *Same as adventure*. |
| **Usage** | Lists every place this message is referenced, under a *"Used in N location(s):"* heading — or, if nothing references it yet, *"This message is not currently used anywhere in the adventure."* A quick way to spot dead messages before you clean them up. (On a brand-new, unsaved message, this just says usage info will be available after saving.) |

In the play screen everything the game says in one turn is a single entry, in which each message keeps its own
font. **Duplicate** keeps the font. Only messages you write here get a font of their own; location and item
descriptions and the built-in system messages use the adventure's Run Font. A message can't go back to the
application's normal font when the adventure has a Run Font: *Same as adventure* always means the Run Font.

## Editing the built-in system messages

Separately from the messages *you* write, Adventure Builder's engine has its
own fixed set of built-in lines — *"I can't do that."*, *"OK."*, *"I already
have the %s."*, *"What now?"*, and dozens more — that it uses for common
situations so a fresh adventure never shows a blank response to a reasonable
action.

You can't add or remove these, but you **can reword or translate them**, per
adventure, from the Adventure Editor's **System Messages** button.
That opens a screen headed *"System Messages for {your title}"* — a grid of
every built-in message with its **Key** and **Current Text**. Double-click a
row to edit it. The dialog shows:

- the **original English** text,
- a short note on what the message is for and where the engine uses it,
- an editable **Text** box.

| Rule | Why |
|------|-----|
| You can only **edit** — no create, delete, or rename. | The catalog is fixed; the engine looks these up by key. |
| Your edits are **per adventure**. | Two adventures can run in different languages without their wording leaking between them. |
| The new text must keep the **same placeholders** (`%s` and the like) as the original. | The engine fills those in at runtime (e.g. the item's name); dropping one would break the message. Save is refused with an error if they don't match. |
| An unedited message has no stored row at all. | It just reads as the default until the first time you change it — so leaving most of them alone costs nothing.|

**The question after every turn.** When the game waits for the player, it asks a
question as the last line of its output — after the opening room and after every
turn. The question is picked at random from messages **2 to 5** (*"What now?"*,
*"What next?"*, *"What should I do now?"*, *"What should I do next?"*), so you can
reword or translate them like any other. To always get the same question, give all
four the same text, or set the standard variable `PROMPT` (see the
[action and condition reference](appendix-a-action-and-condition-reference.md)) to 2, 3, 4 or 5. No question is asked once the game is over.

## What's next

[Chapter 11: Pictures](11-pictures.md) covers the last editing screen — the
images your adventure can show alongside its text.
