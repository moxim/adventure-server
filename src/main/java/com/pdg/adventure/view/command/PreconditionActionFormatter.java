package com.pdg.adventure.view.command;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.AddVariableActionData;
import com.pdg.adventure.model.action.AutoDropActionData;
import com.pdg.adventure.model.action.AutoRemoveActionData;
import com.pdg.adventure.model.action.AutoTakeActionData;
import com.pdg.adventure.model.action.SpeakActionData;
import com.pdg.adventure.model.action.ExamineActionData;
import com.pdg.adventure.model.action.LookActionData;
import com.pdg.adventure.model.action.AutoWearActionData;
import com.pdg.adventure.model.action.BreakActionData;
import com.pdg.adventure.model.action.CallActionData;
import com.pdg.adventure.model.action.ExitActionData;
import com.pdg.adventure.model.action.CreateActionData;
import com.pdg.adventure.model.action.DecrementVariableActionData;
import com.pdg.adventure.model.action.DescribeActionData;
import com.pdg.adventure.model.action.DestroyActionData;
import com.pdg.adventure.model.action.DropActionData;
import com.pdg.adventure.model.action.IncrementVariableActionData;
import com.pdg.adventure.model.action.InventoryActionData;
import com.pdg.adventure.model.action.LoadGameActionData;
import com.pdg.adventure.model.action.AbilityActionData;
import com.pdg.adventure.model.action.LightActionData;
import com.pdg.adventure.model.action.ListAtActionData;
import com.pdg.adventure.model.action.PictureModeActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.action.MesActionData;
import com.pdg.adventure.model.action.MoveItemActionData;
import com.pdg.adventure.model.action.MovePlayerActionData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.model.action.PictureActionData;
import com.pdg.adventure.model.action.PlayActionData;
import com.pdg.adventure.model.action.QuitActionData;
import com.pdg.adventure.model.action.SaveGameActionData;
import com.pdg.adventure.model.action.RemoveActionData;
import com.pdg.adventure.model.action.PrintActionData;
import com.pdg.adventure.model.action.NewLineActionData;
import com.pdg.adventure.model.action.RandomActionData;
import com.pdg.adventure.model.action.SysMesActionData;
import com.pdg.adventure.model.action.DiagnoseVariableActionData;
import com.pdg.adventure.model.action.DiagnoseVariablesActionData;
import com.pdg.adventure.model.action.SetVariableActionData;
import com.pdg.adventure.model.action.SubtractVariableActionData;
import com.pdg.adventure.model.action.TakeActionData;
import com.pdg.adventure.model.action.WearActionData;
import com.pdg.adventure.model.action.TimeActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.ChanceConditionData;
import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.model.condition.HereConditionData;
import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.Adjective2ConditionData;
import com.pdg.adventure.model.condition.AdverbConditionData;
import com.pdg.adventure.model.condition.Noun2ConditionData;
import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.model.condition.PrepositionConditionData;
import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.view.support.ViewSupporter;

/**
 * Renders preconditions and actions to compact, single-line text for the command grids: the
 * commands listing ({@link CommandGrid}) and the Command Chain grid of the {@link CommandEditorView}
 * (e.g. "NOT_HERE dragon", "VAR score >? 3", "SETVAR b_fill = 1", "MOVE apple TO pocket"). Each
 * precondition and each action is one line; the grids stack them in a cell. Pure: depends only on
 * the supplied AdventureData for id -> display-name resolution. No Vaadin UI, so it is
 * unit-testable in isolation.
 */
public class PreconditionActionFormatter {
    private final Map<String, ItemData> itemsById;
    private final Map<String, LocationData> locationsById;
    private final Map<String, PictureData> picturesById;
    private final Map<String, SoundData> soundsById;
    private final Map<String, MessageData> messagesById;
    private final Map<String, SubWorkflowData> subWorkflowsById;
    private final String pocketId;

    public PreconditionActionFormatter(AdventureData adventureData) {
        itemsById = indexItems(adventureData);
        locationsById = adventureData.getLocationData() == null ? Map.of() : adventureData.getLocationData();
        picturesById = adventureData.getPictureData() == null ? Map.of() : adventureData.getPictureData();
        soundsById = adventureData.getSoundData() == null ? Map.of() : adventureData.getSoundData();
        messagesById = adventureData.getMessages() == null ? Map.of() : adventureData.getMessages();
        subWorkflowsById = indexSubWorkflows(adventureData);
        pocketId = adventureData.getPlayerPocket() == null ? null : adventureData.getPlayerPocket().getId();
    }

    public List<String> formatConditions(List<PreConditionData> conditions) {
        if (conditions == null) {
            return List.of();
        }
        return conditions.stream().map(this::formatCondition).toList();
    }

    public String formatCondition(PreConditionData c) {
        return switch (c) {
            case null -> "?";
            case NotConditionData not -> "NOT_" + formatCondition(not.getPreCondition());
            case HereConditionData here -> "HERE " + itemName(here.isTypedItem(), here.getThingId());
            case CarriedConditionData carried -> "CARRIED " + itemName(carried.isTypedItem(), carried.getThingId());
            case WornConditionData worn -> "WORN " + itemName(worn.isTypedItem(), worn.getThingId());
            case PlayerAtConditionData playerAt -> "PLAYER AT " + resolveName(playerAt.getLocationId());
            case ItemAtConditionData itemAt -> "ITEM " + resolveName(itemAt.getThingId()) + " AT " + resolveName(itemAt.getLocationId());
            case EqualsConditionData eq -> "VAR " + txt(eq.getVariableName()) + " =? " + num(eq.getValue());
            case GreaterThanConditionData gt -> "VAR " + txt(gt.getVariableName()) + " >? " + num(gt.getValue());
            case LessThanConditionData lt -> "VAR " + txt(lt.getVariableName()) + " <? " + num(lt.getValue());
            case SameConditionData same -> "VAR " + txt(same.getFirstVariableName()) + " =? " + txt(same.getSecondVariableName());
            case ClickedConditionData clicked -> "CLICKED " + num(clicked.getX()) + ", " + num(clicked.getY());
            case ChanceConditionData chance -> "CHANCE <? " + num(chance.getValue());
            case PrepositionConditionData preposition -> "PREPOSITION =? " + txt(preposition.getPrepositionText());
            case AdverbConditionData adverb -> "ADVERB =? " + txt(adverb.getAdverbText());
            case Noun2ConditionData noun2 -> "NOUN2 =? " + txt(noun2.getNoun2Text());
            case Adjective2ConditionData adjective2 -> "ADJECTIVE2 =? " + txt(adjective2.getAdjective2Text());
            default -> c.getPreconditionName().replace("ConditionData", "").toUpperCase(Locale.ROOT);
        };
    }

    public List<String> formatActions(List<ActionData> actions) {
        if (actions == null) {
            return List.of();
        }
        return actions.stream().map(this::formatAction).toList();
    }

    /** Names an entry that has no words by what it does, e.g. {@code (no words): MESSAGE greeting, EXIT}. */
    public String formatEntryWithoutWords(List<ActionData> actions) {
        List<String> lines = formatActions(actions);
        return lines.isEmpty() ? "(no words)" : "(no words): " + String.join(", ", lines);
    }

    public String formatAction(ActionData a) {
        return switch (a) {
            case null -> "?";
            case SetVariableActionData sv -> "SETVAR " + txt(sv.getVariableName()) + " = " + num(sv.getValue());
            case IncrementVariableActionData iv -> "INCVAR " + txt(iv.getVariableName()) + " += " + num(iv.getValue());
            case DecrementVariableActionData dv -> "DECVAR " + txt(dv.getVariableName()) + " -= " + num(dv.getValue());
            case AddVariableActionData av -> "ADD " + txt(av.getFirstVariableName()) + " TO " + txt(av.getSecondVariableName());
            case SubtractVariableActionData sv -> "DEDUCT " + txt(sv.getFirstVariableName()) + " FROM " + txt(sv.getSecondVariableName());
            case DiagnoseVariablesActionData _ -> "DIAGNOSE_VARS";
            case RandomActionData r -> "RANDOM -> " + txt(r.getVariableName());
            case PrintActionData p -> "PRINT " + txt(p.getVariableName());
            case DiagnoseVariableActionData pv -> "DIAGNOSE_VAR " + txt(pv.getVariableName());
            case MessageActionData m -> "MESSAGE " + resolveMessage(m.getMessageId());
            case MesActionData m -> "MSG " + resolveMessage(m.getMessageId());
            case NewLineActionData _ -> "NEWLINE";
            case PictureModeActionData pm -> "PICTUREMODE " + (pm.getMode() == null ? "?" : pm.getMode().name());
            case ListAtActionData la -> "LISTAT " + resolveContainer(la.getContainerId());
            case SysMesActionData s -> "SYSMESS " + txt(s.getMessageKeyId());
            case CreateActionData cr -> "CREATE " + resolveName(cr.getThingId());
            case DestroyActionData d -> "DESTROY " + itemName(d.isTypedItem(), d.getThingId());
            case DropActionData d -> "DROP " + resolveName(d.getThingId());
            case TakeActionData t -> "TAKE " + resolveName(t.getThingId());
            case WearActionData w -> "WEAR " + resolveName(w.getThingId());
            case RemoveActionData r -> "REMOVE " + resolveName(r.getThingId());
            case AbilityActionData ab -> "ABILITY " + num(ab.getMaxWeight()) + " " + num(ab.getMaxItems());
            case LightActionData l -> "LIGHT " + itemName(l.isTypedItem(), l.getThingId()) + " " + num(l.getLumen());
            case MoveItemActionData mi -> "MOVE " + itemName(mi.isTypedItem(), mi.getThingId()) + " TO " + resolveContainer(mi.getDestinationId());
            case MovePlayerActionData mp -> "MOVE PLAYER TO " + resolveName(mp.getLocationId());
            case DescribeActionData de -> "DESCRIBE " + resolveName(de.getTargetId());
            case PictureActionData p -> "PICTURE " + resolvePictureName(p.getPictureId());
            case PlayActionData p -> "PLAY " + resolveSoundName(p.getSoundId()) + " " + num(p.getTimes());
            case OverlayActionData o -> "OVERLAY " + num(o.getX()) + " " + num(o.getY()) + " " + num(o.getWidth())
                                        + " " + num(o.getHeight()) + " " + resolvePictureName(o.getPictureId());
            case TimeActionData t -> "TIME " + num(t.getSeconds())
                                     + (t.isOnlyWhileNothingTyped() ? " (nothing typed)" : "");
            case LookActionData _ -> "LOOK";
            case ExamineActionData _ -> "EXAMINE";
            case AutoTakeActionData _ -> "AUTOTAKE";
            case SpeakActionData _ -> "SPEAK";
            case AutoDropActionData _ -> "AUTODROP";
            case AutoWearActionData _ -> "AUTOWEAR";
            case AutoRemoveActionData _ -> "AUTOREMOVE";
            case SaveGameActionData _ -> "SAVE";
            case LoadGameActionData _ -> "LOAD";
            case InventoryActionData _ -> "INVENTORY";
            case QuitActionData _ -> "QUIT";
            case BreakActionData _ -> "BREAK";
            case ExitActionData _ -> "EXIT";
            case CallActionData c -> "CALL " + resolveSubWorkflowName(c.getSubWorkflowId());
            default -> a.getActionName().replace("ActionData", "").toUpperCase(Locale.ROOT);
        };
    }

    private String resolveSoundName(String soundId) {
        if (soundId == null || soundId.isBlank()) {
            return "?";
        }
        SoundData sound = soundsById.get(soundId);
        return sound == null ? "?" : sound.getName();
    }

    private String resolvePictureName(String pictureId) {
        if (pictureId == null || pictureId.isBlank()) {
            return "?";
        }
        PictureData picture = picturesById.get(pictureId);
        return picture == null ? "?" : picture.getName();
    }

    private String resolveSubWorkflowName(String subWorkflowId) {
        SubWorkflowData subWorkflow = subWorkflowsById.get(subWorkflowId);
        return subWorkflow == null ? "?" : txt(subWorkflow.getName());
    }

    /**
     * The summary of the referenced message; an id that matches no message is shown verbatim,
     * because at runtime it is then used as the literal message text.
     */
    private String resolveMessage(String id) {
        MessageData message = id == null ? null : messagesById.get(id);
        if (message != null && message.getSummary() != null && !message.getSummary().isBlank()) {
            return message.getSummary();
        }
        return txt(id);
    }

    /** An item by name; "~" for the item the player typed. */
    private String itemName(boolean aTypedItem, String anItemId) {
        return aTypedItem ? VocabularyData.WILDCARD_NOUN : resolveName(anItemId);
    }

    private String resolveName(String id) {
        if (id == null || id.isBlank()) {
            return "?";
        }
        ItemData item = itemsById.get(id);
        if (item != null) {
            return ViewSupporter.formatDescription(item);
        }
        LocationData location = locationsById.get(id);
        if (location != null) {
            return ViewSupporter.getLocationsShortedDescription(location);
        }
        return id;
    }

    /**
     * A container's name for the formatted action: "pocket", the location the container belongs to, or else whatever
     * {@link #resolveName} makes of the id.
     */
    private String resolveContainer(String id) {
        if (id == null || id.isBlank()) {
            return "?";
        }
        if (pocketId != null && pocketId.equals(id)) {
            return "pocket";
        }
        return locationsById.values().stream()
                            .filter(l -> l.getItemContainerData() != null && id.equals(l.getItemContainerData().getId()))
                            .findFirst()
                            .map(ViewSupporter::getLocationsShortedDescription)
                            .orElseGet(() -> itemsById.get(id) instanceof ItemContainerData
                                    ? "Contents of " + resolveName(id) : resolveName(id));
    }

    private static String txt(String s) {
        return (s == null || s.isBlank()) ? "?" : s;
    }

    private static String num(Number n) {
        return n == null ? "?" : String.valueOf(n);
    }

    private static Map<String, SubWorkflowData> indexSubWorkflows(AdventureData data) {
        Map<String, SubWorkflowData> map = new HashMap<>();
        if (data.getWorkflowData() != null) {
            data.getWorkflowData().getSubWorkflows().forEach(s -> map.put(s.getId(), s));
        }
        return map;
    }

    private static Map<String, ItemData> indexItems(AdventureData data) {
        Map<String, ItemData> map = new HashMap<>();
        ViewSupporter.collectAllItems(data).forEach(i -> map.put(i.getId(), i));
        return map;
    }
}
