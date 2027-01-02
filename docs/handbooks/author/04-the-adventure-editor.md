# 4. The Adventure Editor

This is mission control for one adventure — the screen you land on from
**Create Adventure** or from editing an existing one. Every other authoring
screen (locations, items, vocabulary, messages, pictures, workflow) is one click away
from here, and every one of those screens brings you back here when you're
done.

When you create a brand-new adventure, the page heading reads **"A new
adventure awaits!"** — Adventure Builder also quietly creates your player's
starting pocket for you (an empty container ready to hold whatever you let
players carry).

## The fields

| Field | What it's for |
|-------|----------------|
| **Adventure ID** | Read-only. Assigned automatically. |
| **Title** | Required — you can't save without one. |
| **Run Font** | The font of the game text when the adventure is run — see [Chapter 12](12-testing-and-running.md#the-play-screen). Pick from *Default (system)*, *Inter* (clean), *Lora* (serif), *IBM Plex Mono* (terminal), *MedievalSharp* and *Cinzel* (both fantasy), *Oxanium*, *Asimovian* (futuristic), *Audiowide* (retro-futuristic), *Share Tech Mono* (futuristic terminal), *UnifrakturMaguntia* (blackletter), *Special Elite* (worn typewriter), *IM Fell English* (old print), *Courier Prime* (typewriter), and *Caveat*, *Carattere* and *Island Moments* (all handwriting); every entry in the list is drawn in its own font so you can see what you are choosing. Like any other edit it needs a **Save**. |
| **Start Location** | Read-only summary of your adventure's starting room. Set indirectly — see [Chapter 5](05-locations-and-exits.md#choosing-the-starting-location). |
| **Total Locations** | Read-only count, for orientation. |
| **Total Items** | Read-only count, for orientation. |
| **Notes** | A free-text scratchpad. Nothing reads this at play time — it's purely for you, e.g. jotting down plot ideas or a to-do list while you build. |

## The "Manage" buttons

These are your doors into the rest of the adventure:

![A hub-and-spoke diagram of navigation: the Adventure Editor at the center, with spokes out to the sub-editors, and a Test spoke leading to the play screen — every spoke leads back to the center](../images/diagrams/navigation-map.svg)

| Button | Takes you to |
|--------|----------------|
| **Vocabulary** | [Vocabulary & Words](07-vocabulary-and-words.md) |
| **Messages** | [Messages](10-messages.md) |
| **System Messages** | [Messages → the built-in engine messages](10-messages.md#editing-the-built-in-system-messages) |
| **Locations** | [Locations & Exits](05-locations-and-exits.md) |
| **Items** | [Items](06-items.md) (every item across the whole adventure) |
| **Pictures** | [Pictures](11-pictures.md) |
| **Sounds** | [Sounds](11a-sounds.md) |
| **Variables** | [Commands → Variables](08-commands-actions-and-conditions.md#variables) |
| **Workflow I** | [Workflow I](09-workflow.md#workflow-i-runs-when-a-location-is-described) |
| **Workflow II** | [Workflow II](09-workflow.md#workflow-ii-runs-every-turn) |
| **Responses** | [Responses](09-workflow.md#responses-a-fallback-for-a-typed-command) |
| **Sub-workflows** | [Sub-workflows](09-workflow.md#sub-workflows) |

> **Note:** These buttons don't save anything. With unsaved changes in the
> fields above, the app asks first whether you want to leave and lose them;
> press **Save** before you jump to a sub-editor. For a brand-new adventure
> they are greyed out until you have saved it once.

## Back, Test, and Save

Unlike most editors in this app, the Adventure Editor's button row is just
three buttons — **Back**, **Test**, **Save** — not the usual four-button
Cancel/Reset/Back/Save bar described in later chapters.

- **Back** (or **Escape**) returns you to [Your Adventures](03-your-adventures.md).
  With unsaved changes it asks first.
- **Save** is enabled once you've changed something and the **Title** isn't
  empty (an empty title says *"You must provide a title."*), and persists your
  changes. If the save fails, a message says why and your changes stay.
- **Test** launches your adventure in a live play session — see
  [Chapter 12](12-testing-and-running.md). It's disabled until:
  1. This is not a brand-new, never-saved adventure,
  2. you have no unsaved changes (its tooltip says *"Save your changes
     before testing."* until then), and
  3. you've created a location and chosen it as the start location (its
     tooltip says *"This adventure has no location to start in."* until then).

  Once all three hold, the tooltip changes to *"Play through this
  adventure."* and the button lights up.

## What's next

Start with [Chapter 5: Locations & Exits](05-locations-and-exits.md) —
you'll need a start location before **Test** will even unlock.
