# AutoTake2: take the typed item out of a place

## Intent

`take all out of bag` finds the things in the bag (Do All), but `take ~` cannot take them: AutoTake looks only at what
is here or carried. An author needs a Response for each thing. PAW closes this gap with `AUTOT locno.`; the builder gets
the same as an action, **AutoTake2**, with the place as its only setting.

## Goals

- One `~` Response per place takes out any item, also within Do All.
- PAW's order of search, and its answers.
- Move Item no longer leaves a worn item marked as worn when it goes elsewhere.

## Non-goals

- **AutoDrop2** (PAW's AUTOP). Move Item with *the item the player typed* does the job; maybe added later.
- "Not placed" as the place (*dropped by the user*).
- Finding the place from the player's second noun. The author chooses it and guards the Response with preconditions.
- A check that the place is within reach. PAW has none either; the author adds a precondition.

## Approaches considered

- **1. AutoTake2 only**: *chosen by the user*. One new action, closes the gap.
- **2. AutoTake2 and AutoDrop2.** PAW's full pair, but the second mostly repeats Move Item.
- **3. An optional place on AutoTake.** No new action, but one action with two sets of rules.

## Design

### Use

| Response | Preconditions | Actions |
|---|---|---|
| `take` + `~` | Preposition `out`, Noun 2 `bag` | AutoTake2: bag |
| `take` + `~` | Preposition `out`, negated | AutoTake |
| `take` + `all` | Preposition `out`, Noun 2 `bag` | Do All: things in the bag |
| `take` + `all` | Preposition `out`, negated | Do All: things here |

*Changed while building:* the first version ended the entries for the bag with Break. That works only while the item is
taken: a command whose action refuses never reaches its Break, so the normal AutoTake ran as well and picked up another
coin from the floor.

The parser keeps only the last preposition. `out of` works while `of` is not in the vocabulary, or is a synonym of
`out`; as a preposition of its own it would hide `out`. The handbook says so.

### The place

A location, an item that holds things, or the player's pocket: the choices of Create and Do All. The pocket is of use
for characters, who can take something from the player; for the player the answer there is always SM25.

### What happens

The item goes to whoever acts: the player, or the character carrying out an order. The search goes through the place,
then what the actor carries, then what lies where the actor is. A typed adjective narrows all three whenever one of the
items has it. The first of them with a match decides:

| Situation | Answer |
|---|---|
| in the place | taken, SM36 "I now have the coin." |
| several different ones in the place | SM61 "Which coin should I take?" |
| in the place, but it cannot be picked up, or somebody wears it | SM8 |
| the hands are full | SM27; it also ends a Do All |
| too heavy | SM43 |
| only carried, or the place is the actor's own pocket | SM25 "I already have the coin." |
| only lying here | SM45 "The coin isn't in the bag." |
| an item, but elsewhere; or the action runs without a noun | SM52 "There isn't one of those in the bag." |
| the noun names no item | SM8 |

Weight: an item taken out of something the actor carries, at any depth, is not weighed again, because its weight counts
already. The number of things is checked all the same.

### Move Item

An item that goes to another container is no longer worn. One that is refused, or is there already, stays as it was.

### Where the code goes

- `AutoTake2Action`, on `AbstractNounItemAction`, whose search learns a third place. The weight exemption goes into
  `CarryLimits`.
- `AutoTake2ActionData` (`action.AutoTake2`, `containerId`). The place counts as a reference, so it cannot be deleted
  while in use, and an import gives it its new id.
- `AutoTake2ActionEditor` with the place picker (`PlaceChoices`); a place is required. The command lists show
  `AUTOTAKE2 bag`.
- The mapping in `ItemActionMappings`, the editor entry in `ItemActionEditors`.

## Testing

- **Engine, through the game loop:** every row of the table; the adjective; two equal coins; weight with the bag carried
  and not carried; `take all out of bag`; a character taking from the player.
- **Move Item:** worn and moved, worn and refused.
- **Storage:** save and load, a copy with new ids (import works the same way), usage of the place.
- **View (browserless):** the editor, the choices, validation.
- **In the browser, Safari included:** set it up in a demo adventure and play it.

## Documentation

Spec 04, handbook chapter 9 ("Emptying the bag") and appendix A, the limit in the Do All design, `AGENTS-engine.md`,
the changelog.

## Calls made while writing

1. A worn item in the place is not taken (SM8). It matters only when a character takes from the player.
2. Without a noun the answer is SM52, as in PAW. `take xyzzy out of bag` does not get there: the parser drops the
   unknown word, so the bag becomes the first noun and neither entry applies: "I can't do that."
3. No new system messages.
