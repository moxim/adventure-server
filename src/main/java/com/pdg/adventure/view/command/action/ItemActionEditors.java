package com.pdg.adventure.view.command.action;

import java.util.List;

import static com.pdg.adventure.view.command.NameResolver.num;

import com.pdg.adventure.model.action.AbilityActionData;
import com.pdg.adventure.model.action.AutoDropActionData;
import com.pdg.adventure.model.action.AutoRemoveActionData;
import com.pdg.adventure.model.action.AutoTake2ActionData;
import com.pdg.adventure.model.action.AutoTakeActionData;
import com.pdg.adventure.model.action.AutoWearActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.DescribeActionData;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.action.ExamineActionData;
import com.pdg.adventure.model.action.InventoryActionData;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.RemoveActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.model.action.WearActionData;
import com.pdg.adventure.view.command.NameResolver;

/** Actions on items: taking, dropping, wearing, creating, moving and describing them. Editor entries for {@link ActionEditorRegistry}. */
final class ItemActionEditors {

    private ItemActionEditors() {
    }

    static List<ActionEditorEntry<?>> entries() {
        return List.of(
                new ActionEditorEntry<>(TakeActionData.class, 46, "Take",
                        "Player picks up an item",
                        "Take Action", TakeActionData::new, TakeActionEditor::new,
                        (d, n) -> "TAKE " + n.name(d.getThingId())),
                new ActionEditorEntry<>(DropActionData.class, 17, "Drop",
                        "Player drops an item",
                        "Drop Action", DropActionData::new, DropActionEditor::new,
                        (d, n) -> "DROP " + n.name(d.getThingId())),
                new ActionEditorEntry<>(WearActionData.class, 49, "Wear",
                        "Player wears a wearable item",
                        "Wear Action", WearActionData::new, WearActionEditor::new,
                        (d, n) -> "WEAR " + n.name(d.getThingId())),
                new ActionEditorEntry<>(RemoveActionData.class, 40, "Remove (Un-wear)",
                        "Remove a wearable item from the player",
                        "Remove Action", RemoveActionData::new, RemoveActionEditor::new,
                        (d, n) -> "REMOVE " + n.name(d.getThingId())),
                new ActionEditorEntry<>(DestroyActionData.class, 13, "Destroy",
                        "Remove an item from the game permanently",
                        "Destroy Action", DestroyActionData::new, DestroyActionEditor::new,
                        (d, n) -> "DESTROY " + n.itemName(d.isTypedItem(), d.getThingId())),
                new ActionEditorEntry<>(DoAllActionData.class, 16, "Do All",
                        "Run the typed command again for every item that fits",
                        "Do All Action", DoAllActionData::new, DoAllActionEditor::new, ItemActionEditors::doAll, true),
                new ActionEditorEntry<>(CreateActionData.class, 10, "Create Item",
                        "Place an item into a container or location",
                        "Create Action", CreateActionData::new, CreateActionEditor::new,
                        (d, n) -> "CREATE " + n.name(d.getThingId())),
                new ActionEditorEntry<>(MoveItemActionData.class, 28, "Move Item",
                        "Move an item to a different container",
                        "Move Item Action", MoveItemActionData::new, MoveItemActionEditor::new,
                        (d, n) -> "MOVE " + n.itemName(d.isTypedItem(), d.getThingId()) + " TO " + n.container(d.getDestinationId())),
                new ActionEditorEntry<>(LightActionData.class, 23, "Light",
                        "Set an item's light level (lumen)",
                        "Light Action", LightActionData::new, LightActionEditor::new,
                        (d, n) -> "LIGHT " + n.itemName(d.isTypedItem(), d.getThingId()) + " " + num(d.getLumen())),
                new ActionEditorEntry<>(ListAtActionData.class, 24, "ListAt",
                        "Print the items in a location or in your pocket",
                        "List At Action", ListAtActionData::new, ListAtActionEditor::new,
                        (d, n) -> "LISTAT " + n.container(d.getContainerId())),
                new ActionEditorEntry<>(InventoryActionData.class, 22, "Inventory",
                        "Show the player's inventory",
                        "Inventory Action", InventoryActionData::new, (d, adventure) -> new InventoryActionEditor(d),
                        (_, _) -> "INVENTORY"),
                new ActionEditorEntry<>(AbilityActionData.class, 0, "Ability",
                        "Set what the player can carry: the most weight and the most objects",
                        "Ability Action", AbilityActionData::new, AbilityActionEditor::new,
                        (d, n) -> "ABILITY " + num(d.getMaxWeight()) + " " + num(d.getMaxItems())),
                new ActionEditorEntry<>(AutoTakeActionData.class, 4, "AutoTake",
                        "Player picks up the item named by the typed noun",
                        "AutoTake Action", AutoTakeActionData::new, (d, adventure) -> new AutoTakeActionEditor(d),
                        (_, _) -> "AUTOTAKE"),
                new ActionEditorEntry<>(AutoTake2ActionData.class, 5, "AutoTake2",
                        "Player takes the item named by the typed noun out of a place",
                        "AutoTake2 Action", AutoTake2ActionData::new, AutoTake2ActionEditor::new,
                        (d, n) -> "AUTOTAKE2 " + n.place(d.getContainerId())),
                new ActionEditorEntry<>(AutoDropActionData.class, 2, "AutoDrop",
                        "Player drops the item named by the typed noun",
                        "AutoDrop Action", AutoDropActionData::new, (d, adventure) -> new AutoDropActionEditor(d),
                        (_, _) -> "AUTODROP"),
                new ActionEditorEntry<>(AutoWearActionData.class, 6, "AutoWear",
                        "Player wears the item named by the typed noun",
                        "AutoWear Action", AutoWearActionData::new, (d, adventure) -> new AutoWearActionEditor(d),
                        (_, _) -> "AUTOWEAR"),
                new ActionEditorEntry<>(AutoRemoveActionData.class, 3, "AutoRemove",
                        "Player removes the worn item named by the typed noun",
                        "AutoRemove Action", AutoRemoveActionData::new, (d, adventure) -> new AutoRemoveActionEditor(d),
                        (_, _) -> "AUTOREMOVE"),
                new ActionEditorEntry<>(ExamineActionData.class, 18, "Examine",
                        "Describe the item named by the typed noun",
                        "Examine Action", ExamineActionData::new, (d, adventure) -> new ExamineActionEditor(d),
                        (_, _) -> "EXAMINE"),
                new ActionEditorEntry<>(DescribeActionData.class, 12, "Describe",
                        "Show the description of an item or location",
                        "Describe Action", DescribeActionData::new, DescribeActionEditor::new,
                        (d, n) -> "DESCRIBE " + n.name(d.getTargetId())));
    }

    private static String doAll(DoAllActionData anAction, NameResolver someNames) {
        return "DO ALL " + switch (anAction.getScope()) {
            case HERE -> "here";
            case DROPPABLE -> "carried";
            case WEARABLE -> "wearable";
            case WORN -> "worn";
            case INSIDE -> "in " + someNames.place(anAction.getContainerId());
        };
    }
}
