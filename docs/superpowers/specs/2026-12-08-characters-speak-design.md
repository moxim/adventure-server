# Items that hold things, quoted sentences, and the Speak action — design

Status: built (2026-12-08), see the plan `docs/superpowers/plans/2026-12-08-characters-speak.md`. The reply frame is the
whole of SM78, article included, so that call 4 holds.

## Intent

Authors want characters the player can talk to and give orders. A character is an ordinary item that can hold
things and has a table of **Orders**:

```
> say to cat "get coin"
The cat says: "I now have the coin."
> say to cat "inventory"
The cat says: "I have with me:
a coin."
```

To get this, an author makes the cat an item that can hold things, adds the order `get ~` with the action
AutoTake, the order `inventory` with Inventory, and one Response `say ~` with the new action **Speak**.

## Decided with the product owner

- A character is an item that can hold things. There is no separate Character class and no "Character" flag.
- An item that holds things **is** a container (`GenericContainer`). Reuse existing code, refactoring where needed;
  `CarryLimits` stays.
- `isContainable` keeps its meaning (the thing can be put into a container). A character may be containable
  (a cat that is carried home). **Move Item works as before.**
- The parser stacks the logical sentences found inside quotes.
- **Speak** finds the addressed item the way the take and drop actions find theirs, and runs that item's Orders.
- A character's replies are prefixed with its name: `The cat says: "I now have the coin."`

## Builder's calls (check these)

| #  | Call |
|----|------|
| 1  | **Inside an order, "carried", "pocket" and "here" are the character's.** Take fills the character's container, Drop puts things where the character is. See "Who is acting". |
| 2  | "Stacking" means several sentences in one quote (`"get coin and drop key"`), run in order. Quotes inside quotes are not supported. |
| 3  | Quote marks are `"` and the curly forms `“ ” „` (Safari inserts them) and `« »`. `'` is not one (`don't`). A quote that is never closed runs to the end of the line. |
| 4  | The reply prefix is "The" + adjective + noun, from a new system message the author can reword. A proper name reads "The bob"; there is no per-item override. |
| 5  | Everything an order says, including Message actions and failures, goes inside the quotation marks. Authors write order texts in the character's voice. |
| 6  | An order that is not in the table is answered with SM8 ("I can't do that."), spoken by the character; one in words nobody knows is answered with SM6 (accepted 2026-12-28). No per-character refusal text. |
| 7  | The first sentence in a quote that fails ends the quote, and the rest of the player's line, as a failed command does today. |
| 8  | A whole `say` line is one turn: `TURNS` goes up once and Processes run once, however many sentences are quoted. |
| 9  | Held things count: their weight adds to their holder's weight, and their light lights the location. |
| 10 | The editor refuses to delete an item, or to untick "Can hold things", while it holds something. Destroy (in the game) takes the contents along. |
| 11 | Held things are neither "here" nor "carried" for the player. The player gets them through an order or an explicit action. Their commands do not run either (accepted 2026-12-28). |

## Goals, non-goals, anti-goals

- **Goal:** an author can build a cat that fetches a coin and hands it over, without code.
- **Non-goals:** shared order tables, mood or attitude, characters that act on their own, nested quotes, free
  conversation, listing contents automatically in an item's description, opening/closing/locking containers.
- **Anti-goals:** any change for adventures that use none of this; a usage check that misses references made in
  orders or by held items.

## Approaches

Holding things:
1. A separate `Character` entity like `Location`. Own views and storage; the most work.
2. **Items that can hold things (chosen by the owner).** A container is already an item in the code
   (`GenericContainer extends Item`, `ItemContainerData extends ItemData`). Gives bags and chests as well.
3. Option 2 with a Character layer on top. More work, no gain.

Giving the order:
1. **Quoted text (chosen).** The parser can keep it apart from the outer command.
2. `tell cat to get coin`. The flat parser keeps only the last verb, so this reads as `get`.

## 1. Items that hold things

### Data and runtime
- A holding item is stored as an `ItemContainerData` and runs as a `GenericContainer`; both are items already. It
  sits in a container like any item (`parentContainer`), and what it holds has it as `parentContainer`. No new
  class, and no new field for the holding itself. Existing items stay plain items; no migration.
- `ItemService.saveItem` must save into the collection of the object's class: today it writes `items` for every
  object. A location's list then mixes references into `items` and `containers`; the first build step proves that
  this loads.
- **Mapping:** `ItemContainerMapper` maps the holders among a container's items with itself, recursively, and
  registers them both as items and as containers. It already depends on `ItemMapper`; the reverse dependency would
  be a Spring cycle.
- `add()` refuses the container itself and anything it is already inside (SM65). Move Item adds to the destination
  before removing from the old container: today a refused move makes the item vanish.
- The maximum weight is a new optional `ItemContainerData.maxWeight`. Like the player's limit it is checked by
  Take and AutoTake (`CarryLimits`), not by Move Item.
- A holder's `getWeight()` includes what it holds; the location's light sum recurses (call 9). `CarryLimits` is
  unchanged.
- Saved games read the item and container registries, so they cover contents once holders are registered.
- Duplicate, export and import follow every DBRef already (`AdventureDocumentGraph`).

### Editor
- Item editor: a checkbox **Can hold things**, a **Maximum number of things** (default 10), a **Maximum
  weight** (empty means unlimited), and a button **Contents** that lists the held items, where they are created and edited like a location's items. Ticking or
  unticking converts the stored item between `ItemData` and `ItemContainerData`, keeping its id.
- Container pickers (Move Item, Create, List At) offer holders, labelled "Contents of the small cat".

### Places that stop at one level today
Each must also see held items:
`ViewSupporter.collectAllItems` / `collectAllContainers`, the item and container names in
`PreconditionActionFormatter`, `AdventureRouteResolver` (opening a held item), the item lists and counts, and
`ItemUsageTracker`'s location check. `ActionScanner` and `WordUsageTracker` already walk nested containers.

Deletion checks also have to cover container ids: a Move Item, Create or List At that names a holder as a container
blocks deleting it, unticking the box, and deleting the location it is in.

## 2. Quoted sentences in the parser

- The parser cuts quoted text out **before** it splits on `.` and `,`, so punctuation inside a quote never splits
  the player's line.
- The quoted text is parsed like a line of its own (same vocabulary, same splitting on `and`, `.`, `,`, same
  verb carry-over) into a list of logical sentences. The list belongs to the sentence in which the quote opened.
  A separator directly before the quote (`say to cat, "get coin"`) does not end that sentence.
- Pronouns and verb carry-over inside a quote start empty and do not change the outer ones.
  `"get coin and drop it"` works; an `it` with nothing before it inside the quote rejects the line, as it does today.
- `GenericCommandDescription` carries the list. It is not part of equality or command matching.
- `GameLoop` puts the list into `GameContext` for **every** sub-command, empty or not, so a quote cannot leak into
  a later command.
- Input without quotes parses exactly as before.

## 3. The Speak action

`SpeakAction` has no parameters. It needs the usual data class, mapper, editor entry and formatter text (`SPEAK`).
The engine knows no word "say": the author adds the verb and the Response `say ~`.

### Finding the addressee
By the outer noun and adjective, among items that have at least one order:

1. in the current location; if none there,
2. in the player's pocket.

The adjective narrows as in the Auto actions. Several different matches in the same place ask back.

| Case | Reply | Result |
|------|-------|--------|
| nothing quoted | "Say what?" | failure |
| no noun | "Whom should I talk to?" | failure |
| several in one place | "Which cat do you mean?" | failure |
| there, but without orders | "Nothing happens." | failure |
| a known item, not there | SM26 | failure |
| not an item | SM8 | failure |

The four new texts and the reply frame `%1$s says: "%2$s"` are new system messages after SM77.

### Running the orders
For each quoted sentence, in order:
- set the current verb, noun, adjective, preposition, adverb and second noun to that sentence's;
- look up the addressee's Orders: exact match first, then the `~` noun, as Responses do;
- run the matching chain (preconditions, actions, Break as usual);
- frame what it said with the character's name; an order that says nothing adds nothing.

Speak restores the outer words and the actor in a `finally`, because Processes run afterwards and read them. A
Speak inside an order finds nothing quoted, so it cannot loop. Speak succeeds only if every sentence did.

### Who is acting
`GameContext` gets an **actor**: normally the player, during an order the addressee. `getPocket()` keeps meaning
the player's pocket; two new lookups serve the actions below:
- **actor's container:** the pocket, or the character's contents;
- **actor's place:** the container of the location the actor is in. For a character the player carries, that is the
  current location. It is *not* the player's location once the character has walked off.

| Follows the actor | Always the player |
|-------------------|-------------------|
| Take, Drop, the Auto actions, Examine, Inventory; the Carried and Here conditions | Player At, Move Player, Look, Ability, save/load/quit, pictures and sound, the lookup of typed commands |

Carry limits apply to the character's container. An addressee that cannot hold things answers SM8 to anything that
needs a container.

### The Orders table
- `ItemData.ordersData`, the same structure as the item's commands but separate: orders never answer the player's
  own typing, and item commands are never run as orders.
- Item editor button **Orders (n)**, on every item, opening the existing command list and command editor for that
  table.
- `ActionScanner` walks orders too, so every usage check (items, locations, words, messages, pictures, sounds,
  variables) sees them. An item's own orders do not block its deletion.

## Known rough edges
- Move Item speaks its built-in text (SM56, "I put the %1$s into the %2$s."), also when a character "walks" by
  moving itself. Rewording SM56 changes it everywhere.
- A character that can walk is containable, so the player can pick it up unless the author gives it a `take`
  command that refuses.

## Testing and checking
- Parser: quotes with punctuation, several sentences, curly marks, unclosed, separator before the quote, pronouns,
  and unchanged results without quotes.
- Speak: every row of the reply table; get, drop, give, inventory; a character that moved away; carried character;
  outer words restored.
- Holding: cycle refusal, weight, light, save and load, duplicate and export/import, each deletion check.
- Browser, on a throwaway database: build the cat from "Intent" and play it.
- Update the specs, the author handbook (including appendix A) and the CHANGELOG.

## Left to the builder
Routes and layout for Contents and Orders, how the command views learn which table they edit, wording of editor labels. A held item gets its holder's `locationId`.

Build order: holding, then the parser, then Speak.
