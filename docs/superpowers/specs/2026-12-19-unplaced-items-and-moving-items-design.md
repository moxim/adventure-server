# Items that are not placed, and moving items

## Intent

Two things an author cannot do today:

1. **Have an item that is nowhere when the game starts**, for a Create action to bring into play later. Today every
   item must be created in a location or in an item that holds things.
2. **Change where an item starts.** The handbook says "create it there instead". The Move Item action moves things
   while the game is played; this is about the editor.

PAW knows the first as *not-created* (location 252), and gives it to every new object.

What exists today (2026-12-19):

- **The engine copes with items that are nowhere.** `CreateAction` accepts a thing without a parent container,
  `DestroyAction` leaves one behind, and `GameStateSnapshotter` treats an item in no container as "nowhere".
- **The stored adventure does not.** An item exists only in the list of a container: a location's, the pocket's, or
  that of an item that holds things.
- **The views do not.** Every item, contents, command and order route contains `:locationId`, and the item is looked
  up below that location. An item in the pocket has the same problem: no view lists or edits it.

## Goals

- Create, find, edit, delete and give commands and orders to an item wherever it starts: not placed, in the player's
  pocket, in a location, or in an item that holds things.
- Move an item between all of these, together with what it holds.
- Adventures, saved games and export files made before this keep working without a migration.

## Non-goals

- Changing Move Item, Destroy or the typed-item (`~`) actions.
- Moving several items at once, drag and drop, undo of a move.
- A general limit check when an item is *created* in a full container (there is none today).
- A condition "does not exist yet". PAW authors guard a Create with `ISAT object 252`; here an author needs a variable
  for that, as today.
- Redirects from the old item URLs. There is no production environment.

## Anti-goals

- "Not placed" showing up as if it were a place in the game: never on the map, as a start location, or as the
  destination of an action.
- An item lost or stored twice by a move.

## Approaches considered

- **A. "Not placed" list in the adventure, item routes without a location**: *chosen by the user*. A link to an
  item stays valid when the item moves, and pocket items become editable by the same change. Costs the most route
  changes.
- **B. The list, plus a placeholder location id in today's routes.** Fewer changes, but links break with each move
  and every view has to know the placeholder.
- **C. A hidden "limbo" location.** Almost no view work, but it would have to be filtered out of the map, the
  location lists and pickers, the start location and the usage lists.

## Design

### Storage

- `AdventureData` gets `unplacedItems`, an embedded `ItemContainerData` created in the constructor. An adventure stored
  without the field reads as an empty list, so there is no startup migration.
- The list's own id must not appear in a URL or an action: such an older adventure gets a new one on each load until
  it is saved. Its `maxSize` (10 by default) is never checked.
- `parentContainerId` is always the id of the list the item is in. `locationId` is the location it is in, at any
  depth, and `null` when not placed or in the pocket.
- `OwnedDocuments.embeddedIn` includes the list. Import and duplicate take the ids they check and renew from there;
  without this, a copy would share item ids with the original.
- `AdventureExporter.FORMAT_VERSION` becomes 4, with an upgrade step that changes nothing. Otherwise an older builder
  would import the file and silently lose the items that are not placed.

### How many things a location holds

Asked for by the user after the first version of this design: a location gets the field **Maximum number of things**,
as an item that holds things has, with the default 99. The author can change it; it must be at least 1.

Until now every location was stored with a limit of 10 that no view showed. The new limit is a field of its own,
`LocationData.maxItems`, and replaces the one in the location's container. A location stored without it reads as 99, so
existing locations get the new default without a migration. An item that holds things keeps its default of 10.

### Walks over an adventure's items

`ItemTree.all` adds the list after the pocket. That covers the item pickers, `NameResolver` and
`AdventureContents.collectAllItems`. `ActionScanner` and `WordUsageTracker` walk by themselves and need it too; the
scanner labels these items `Item 'ghost' (not placed)`. Missing one would let an author delete a word or message that
is still in use.

`AdventureContents.collectAllContainers` does **not** return the list itself, because it feeds the pickers of
destinations. It does return the items that hold things in it: putting something into a chest that has not appeared
yet is fine.

### Engine

- `AdventureMapper` registers the items that are not placed, and what they hold, before any command is mapped, and
  maps their commands with the others. The list itself is not registered as a container, so these items have no parent
  when the run starts.
- **Create ignores "Can be picked up".** `GenericContainer.add` refuses an item without that tick ("I can't put the
  … into the …"), so a ghost or a statue could not be created. Create is the author's doing, not the player's, so the
  tick should not matter. Today it can even lose the item: creating it where it already is takes it out first, and
  then the refusal leaves it nowhere. A full container and an item put into itself are still refused. Move Item keeps its rule.

### Routes

All below `author/adventures/:adventureId/`:

| View | Route |
|------|-------|
| Item editor | `items/:itemId/edit` |
| New item | `items/new`, with the query parameter `in=<container id>`; without it the item is not placed |
| Contents | `items/:itemId/contents` |
| Commands | `items/:itemId/commands`, `…/commands/new`, `…/commands/:commandId/edit` |
| Orders | `items/:itemId/orders`, `…/orders/new`, `…/orders/:commandId/edit` |

- A location's own commands and its item list (`locations/:locationId/items`) keep their routes.
- `AdventureRouteResolver` finds an item in the whole adventure. An unknown item forwards to All Items; an unknown
  `in` does too, rather than creating the item somewhere the author did not ask for.
- `HeldItemEditorView` goes: a new item in a holder is `items/new?in=<holder id>`. With one routed item editor left,
  `AbstractItemEditorView` and `ItemEditorView` can become one class.
- **Back** from the item editor: All Items if the author came from there. Otherwise the list the item is in now: the
  location's items, the holder's Contents, or All Items for the pocket and items that are not placed.

### Views

**All Items** lists every item. The *Location* column becomes **Starts in**:

```
Create in [ Not placed        v ]   Adjective  Noun    Starts in
[ + Create Item ]                   pale       ghost   Not placed
                                    brass      lamp    your pocket
                                    old        coin    Contents of leather bag (Market square)
                                    heavy      anvil   Smithy
```

**Create in** offers, in this order: Not placed (preselected), your pocket, the locations, the items that hold things.
Create Item is therefore always enabled. The search also finds the text in *Starts in*.

**Move to…** is in the context menu of All Items, of a location's items and of Contents, between Find Usage and
Delete. It opens a dialog:

```
Move 'leather bag' to…
It holds 2 thing(s), which move with it.
[ Destination               v ]
              [ Cancel ] [ Move ]
```

- The destinations are those of Create in, without where the item already is, and without the item itself and
  anything inside it.
- **Move** is enabled once a destination is chosen. It saves immediately, closes the dialog and refreshes the list.
- A destination holding its maximum number of things is refused with a message in the dialog. The weight limit does
  not count, as for Move Item. The "Not placed" list has no limit.
- Containers may be nested at most 30 deep (`OwnedDocuments.MAX_CONTAINER_DEPTH`); a move beyond that is refused.
- "Can be picked up" does not matter, as when an item is created in a place.
- An item that leaves the pocket is no longer worn, as with Drop in the game. Otherwise a move changes nothing but the
  place.
- If saving fails, the item goes back to where it was and the error is shown.

**Item editor:** the read-only *Location ID* becomes a read-only **Starts in**. There is no picker here: moving
saves at once, which does not go together with the editor's Save and Reset.

**Create action editor:** offers your pocket as a destination, and its description says "in a location or
container". The pocket is stored by its container id, which the engine already resolves.

### Where the rules live

A plain class `ItemPlacement` in `view/item/` owns the destinations with their labels, why a move is refused, and the
move itself: take out, put in, and correct `parentContainerId` and the `locationId` of the item and all it holds. The
item editor uses it for new items. It is tested without a UI.

## Testing

- **`ItemPlacement`:** a move between each kind of place; nested contents keep their parent and get the new location;
  itself, its contents, full and too deep are refused; Worn is
  cleared when leaving the pocket; a failed save puts the item back.
- **Storage:** an adventure without the field loads; save and load keeps the list; duplicate and export/import give
  the items new ids and keep the actions pointing at them; a version 3 file still imports.
- **Engine:** an item that is not placed is not found, listed or taken; Create brings it to a location, the pocket and
  a container, also without "Can be picked up"; its commands work afterwards; save and load of a game before and after
  it is created.
- **Trackers:** words, messages, items and locations named only by an item that is not placed count as used.
- **Views (browserless):** create in each kind of place, edit, commands, orders and Back for an item that is not
  placed and one in the pocket; the Move dialog.
- **In the browser, Safari included:** create a ghost that is not placed, add a Create action, run the game; move a
  filled bag from a location to the pocket.

## Documentation

Specs 02, 03, 04, 05 and 07; handbook chapters 6 and 13 (both say items cannot be moved in the editor) and appendix A
(Create's destinations); `AGENTS-architecture.md` and `AGENTS-views.md` where they list the places items live; the
changelog.

## Calls made while writing, not discussed yet

1. Create ignores "Can be picked up" (see Engine). A Create that is refused today would
   work.
2. Moving a worn item out of the pocket clears *Is worn*.
3. Export format 4, so older builders refuse the file instead of losing items.
4. *Location ID* in the item editor is replaced by *Starts in*.
5. Old item URLs stop working without a redirect.

## Left to the builder

Class and method names other than `ItemPlacement`, the wording of messages, and the order of the work, as long as the
tests pass after each step.
