package com.pdg.adventure.view.command.action;

import java.util.List;

import static com.pdg.adventure.view.command.NameResolver.num;
import static com.pdg.adventure.view.command.NameResolver.txt;

import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.action.ClickModeActionData;
import com.pdg.adventure.model.action.InkActionData;
import com.pdg.adventure.model.action.MesActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.action.NewLineActionData;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.model.action.PaperActionData;
import com.pdg.adventure.model.action.PictureActionData;
import com.pdg.adventure.model.action.PictureModeActionData;
import com.pdg.adventure.model.action.PlayActionData;
import com.pdg.adventure.model.action.SysMesActionData;

/** Actions that show text, pictures and sounds. Editor entries for {@link ActionEditorRegistry}. */
final class MediaActionEditors {

    private MediaActionEditors() {
    }

    static List<ActionEditorEntry<?>> entries() {
        return List.of(
                new ActionEditorEntry<>(InkActionData.class, 21, "Ink",
                        "Write everything from now on in this colour",
                        "Ink Action", InkActionData::new, InkActionEditor::new,
                        (d, n) -> "INK " + GameColour.describe(d.getColour())),
                new ActionEditorEntry<>(PaperActionData.class, 33, "Paper",
                        "Give the play area a background in this colour",
                        "Paper Action", PaperActionData::new, PaperActionEditor::new,
                        (d, n) -> "PAPER " + GameColour.describe(d.getColour())),
                new ActionEditorEntry<>(MessageActionData.class, 27, "Message",
                        "Display a message to the player",
                        "Message Action", MessageActionData::new, MessageActionEditor::new,
                        (d, n) -> "MESSAGE " + n.message(d.getMessageId())),
                new ActionEditorEntry<>(MesActionData.class, 30, "Msg",
                        "Display a message without ending the line; the next text continues on it",
                        "Msg Action", MesActionData::new, MesActionEditor::new,
                        (d, n) -> "MSG " + n.message(d.getMessageId())),
                new ActionEditorEntry<>(SysMesActionData.class, 45, "SystemMsg",
                        "Display one of the system messages, e.g. \"OK.\", without ending the line",
                        "SystemMsg Action", SysMesActionData::new, (d, adventure) -> new SysMesActionEditor(d),
                        (d, n) -> "SYSMESS " + txt(d.getMessageKeyId())),
                new ActionEditorEntry<>(NewLineActionData.class, 31, "NewLine",
                        "End the line, so the next text starts on a new line",
                        "NewLine Action", NewLineActionData::new, (d, adventure) -> new NewLineActionEditor(d),
                        (_, _) -> "NEWLINE"),
                new ActionEditorEntry<>(PictureActionData.class, 34, "Picture",
                        "Show a picture to the player",
                        "Picture Action", PictureActionData::new, PictureActionEditor::new,
                        (d, n) -> "PICTURE " + n.picture(d.getPictureId())),
                new ActionEditorEntry<>(PictureModeActionData.class, 35, "PictureMode",
                        "Decide when a location's picture is shown on arrival: ON, OFF or DEFAULT",
                        "PictureMode Action", PictureModeActionData::new, PictureModeActionEditor::new,
                        (d, n) -> "PICTUREMODE " + (d.getMode() == null ? "?" : d.getMode().name())),
                new ActionEditorEntry<>(ClickModeActionData.class, 9, "ClickMode",
                        "Decide whether the player can click the picture: ON or OFF",
                        "ClickMode Action", ClickModeActionData::new, ClickModeActionEditor::new,
                        (d, n) -> "CLICKMODE " + (d.getMode() == null ? "?" : d.getMode().name())),
                new ActionEditorEntry<>(OverlayActionData.class, 32, "Overlay",
                        "Lay a picture over an area of the picture on show",
                        "Overlay Action", OverlayActionData::new, OverlayActionEditor::new,
                        (d, n) -> "OVERLAY " + num(d.getX()) + " " + num(d.getY()) + " " + num(d.getWidth())
                        + " " + num(d.getHeight()) + " " + n.picture(d.getPictureId())),
                new ActionEditorEntry<>(PlayActionData.class, 36, "Play",
                        "Play a sound, or stop it with 0",
                        "Play Action", PlayActionData::new, PlayActionEditor::new,
                        (d, n) -> "PLAY " + n.sound(d.getSoundId()) + " " + num(d.getTimes())));
    }
}
