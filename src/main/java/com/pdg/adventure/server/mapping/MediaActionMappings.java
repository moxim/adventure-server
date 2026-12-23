package com.pdg.adventure.server.mapping;

import org.springframework.stereotype.Component;

import java.util.List;

import static com.pdg.adventure.server.mapping.ActionMapping.map;

import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.PictureMode;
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
import com.pdg.adventure.server.action.ClickModeAction;
import com.pdg.adventure.server.action.InkAction;
import com.pdg.adventure.server.action.MesAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.action.NewLineAction;
import com.pdg.adventure.server.action.OverlayAction;
import com.pdg.adventure.server.action.PaperAction;
import com.pdg.adventure.server.action.PictureAction;
import com.pdg.adventure.server.action.PictureModeAction;
import com.pdg.adventure.server.action.PlayAction;
import com.pdg.adventure.server.action.SysMesAction;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.exception.ConfigurationException;
import com.pdg.adventure.server.storage.message.SystemMessageKey;

/** Mappings of the actions that show text, pictures or play sounds. */
@Component
public class MediaActionMappings implements ActionMappingCatalogue {

    @Override
    public List<ActionMapping<?>> mappings() {
        return List.of(
                map(MessageActionData.class, (d, run) -> new MessageAction(text(run, d.getMessageId()),
                                                                           run.messages().getFont(d.getMessageId()))),
                map(MesActionData.class, (d, run) -> new MesAction(text(run, d.getMessageId()),
                                                                   run.messages().getFont(d.getMessageId()))),
                map(SysMesActionData.class, (d, run) -> new SysMesAction(
                        SystemMessageKey.fromId(d.getMessageKeyId())
                                        .orElseThrow(() -> new ConfigurationException(
                                                "SystemMsg action refers to an unknown system message: "
                                                + d.getMessageKeyId())))),
                map(NewLineActionData.class, (d, run) -> new NewLineAction()),
                map(PictureActionData.class, (d, run) -> new PictureAction(d.getPictureId(), run.game())),
                map(PictureModeActionData.class, (d, run) -> new PictureModeAction(
                        d.getMode() == null ? PictureMode.DEFAULT : d.getMode(), run.game())),
                map(ClickModeActionData.class, (d, run) -> new ClickModeAction(
                        d.getMode() == null ? ClickMode.OFF : d.getMode(), run.game())),
                map(InkActionData.class, (d, run) -> new InkAction(colour(d.getColour()), run.game())),
                map(PaperActionData.class, (d, run) -> new PaperAction(colour(d.getColour()), run.game())),
                map(OverlayActionData.class, (d, run) -> new OverlayAction(d.getX(), d.getY(), d.getWidth(),
                                                                           d.getHeight(), d.getPictureId(),
                                                                           run.game())),
                map(PlayActionData.class, (d, run) -> new PlayAction(d.getSoundId(), d.getTimes(), run.game())));
    }

    /** Null, the default colour, when none is stored; only a valid colour may get as far as the page's CSS. */
    private static GameColour colour(String aStoredColour) {
        if (aStoredColour == null || GameColour.DEFAULT.equals(aStoredColour)) {
            return null;
        }
        return GameColour.parse(aStoredColour)
                         .orElseThrow(() -> new ConfigurationException("Not a colour: " + aStoredColour));
    }

    /** The message's text, or its id when the adventure has no such message. */
    private static String text(RunContext aRun, String aMessageId) {
        String message = aRun.messages().getMessage(aMessageId);
        return message == null ? aMessageId : message;
    }
}
