package com.pdg.adventure.server.mapping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pdg.adventure.api.Action;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.PictureMode;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.action.InkActionData;
import com.pdg.adventure.model.action.PaperActionData;
import com.pdg.adventure.model.action.MesActionData;
import com.pdg.adventure.model.action.MessageActionData;
import com.pdg.adventure.model.action.NewLineActionData;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.model.action.PictureActionData;
import com.pdg.adventure.model.action.ClickModeActionData;
import com.pdg.adventure.model.action.PictureModeActionData;
import com.pdg.adventure.model.action.PlayActionData;
import com.pdg.adventure.model.action.SysMesActionData;
import com.pdg.adventure.server.action.InkAction;
import com.pdg.adventure.server.action.MesAction;
import com.pdg.adventure.server.action.MessageAction;
import com.pdg.adventure.server.action.OverlayAction;
import com.pdg.adventure.server.action.PaperAction;
import com.pdg.adventure.server.action.PictureAction;
import com.pdg.adventure.server.action.ClickModeAction;
import com.pdg.adventure.server.action.PictureModeAction;
import com.pdg.adventure.server.action.PlayAction;
import com.pdg.adventure.server.action.SysMesAction;
import com.pdg.adventure.server.engine.FontMarkup;
import com.pdg.adventure.server.engine.RunContext;
import com.pdg.adventure.server.exception.ConfigurationException;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.support.TestRuns;

/** The mappings of {@link MediaActionMappings}; carries over the assertions of the former per-type mapper tests. */
class MediaActionMappingsTest {

    private final ActionMappingRegistry registry = new ActionMappingRegistry(List.of(new MediaActionMappings()));
    private final RunContext run = TestRuns.empty();

    private Action map(ActionData aData) {
        aData.setId("id");
        return registry.toAction(aData, run);
    }

    private static MesActionData mes(String aMessageId) {
        MesActionData data = new MesActionData();
        data.setMessageId(aMessageId);
        return data;
    }

    private static MessageActionData message(String aMessageId) {
        MessageActionData data = new MessageActionData();
        data.setMessageId(aMessageId);
        return data;
    }

    @Test
    void mes_looksUpTheText() {
        run.messages().addMessage("note", "Meet me at midnight.");

        assertThat(((MesAction) map(mes("note"))).getMessage()).isEqualTo("Meet me at midnight.");
    }

    @Test
    void mes_fallsBackToMessageIdWhenNotFound() {
        assertThat(((MesAction) map(mes("unknown"))).getMessage()).isEqualTo("unknown");
    }

    @Test
    void mes_carriesTheMessagesFontIntoTheAction() {
        run.messages().addMessage("note", "Meet me at midnight.", AdventureFont.SPECIAL_ELITE);

        MesAction result = (MesAction) map(mes("note"));

        assertThat(result.getFont()).isEqualTo(AdventureFont.SPECIAL_ELITE);
        assertThat(result.execute().getResultMessage())
                .isEqualTo(FontMarkup.wrap("Meet me at midnight.", AdventureFont.SPECIAL_ELITE));
    }

    @Test
    void mes_treatsAMissingFontAsTheDefaultFont() {
        run.messages().addMessage("note", "Plain text.");

        MesAction result = (MesAction) map(mes("note"));

        assertThat(result.getFont()).isEqualTo(AdventureFont.DEFAULT);
        assertThat(result.execute().getResultMessage()).isEqualTo("Plain text.");
    }

    @Test
    void message_looksUpTheText() {
        run.messages().addMessage("note", "Meet me at midnight.");

        assertThat(((MessageAction) map(message("note"))).getMessage()).isEqualTo("Meet me at midnight.");
    }

    @Test
    void message_fallsBackToMessageIdWhenNotFound() {
        assertThat(((MessageAction) map(message("unknown"))).getMessage()).isEqualTo("unknown");
    }

    @Test
    void message_carriesTheMessagesFontIntoTheAction() {
        run.messages().addMessage("note", "Meet me at midnight.", AdventureFont.SPECIAL_ELITE);

        MessageAction result = (MessageAction) map(message("note"));

        assertThat(result.getFont()).isEqualTo(AdventureFont.SPECIAL_ELITE);
        assertThat(result.execute().getResultMessage())
                .isEqualTo(FontMarkup.wrap("Meet me at midnight.", AdventureFont.SPECIAL_ELITE));
    }

    @Test
    void message_treatsAMissingFontAsTheDefaultFont() {
        run.messages().addMessage("note", "Plain text.");

        MessageAction result = (MessageAction) map(message("note"));

        assertThat(result.getFont()).isEqualTo(AdventureFont.DEFAULT);
        assertThat(result.execute().getResultMessage()).isEqualTo("Plain text.");
    }

    @Test
    void sysMes_resolvesTheKey() {
        SysMesActionData data = new SysMesActionData();
        data.setMessageKeyId("15");

        SysMesAction result = (SysMesAction) map(data);

        assertThat(result.getMessageKey()).isEqualTo(SystemMessageKey.SM15);
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void sysMes_withAnUnknownKey_isAConfigurationError() {
        SysMesActionData data = new SysMesActionData();
        data.setMessageKeyId("nope");

        assertThatThrownBy(() -> map(data)).isInstanceOf(ConfigurationException.class).hasMessageContaining("nope");
    }

    @Test
    void newLine_keepsTheId() {
        assertThat(((com.pdg.adventure.server.action.NewLineAction) map(new NewLineActionData())).getId())
                .isEqualTo("id");
    }

    @Test
    void picture_keepsThePictureId() {
        PictureActionData data = new PictureActionData();
        data.setPictureId("treasure-chest");

        assertThat(((PictureAction) map(data)).getPictureId()).isEqualTo("treasure-chest");
    }

    @Test
    void pictureMode_keepsTheModeAndTheId() {
        PictureModeActionData data = new PictureModeActionData();
        data.setMode(PictureMode.ON);

        PictureModeAction result = (PictureModeAction) map(data);
        result.execute();

        assertThat(run.game().getPictureMode()).isEqualTo(PictureMode.ON);
        assertThat(result.getMode()).isEqualTo(PictureMode.ON);
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void clickMode_keepsTheModeAndTheId() {
        ClickModeActionData data = new ClickModeActionData();
        data.setMode(ClickMode.ON);

        ClickModeAction result = (ClickModeAction) map(data);
        result.execute();

        assertThat(run.game().getClickMode()).isEqualTo(ClickMode.ON);
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void clickMode_withoutAMode_isOff() {
        assertThat(((ClickModeAction) map(new ClickModeActionData())).getMode()).isEqualTo(ClickMode.OFF);
    }

    @Test
    void pictureMode_withoutAMode_fallsBackToTheDefaultMode() {
        assertThat(((PictureModeAction) map(new PictureModeActionData())).getMode()).isEqualTo(PictureMode.DEFAULT);
    }

    @Test
    void overlay_newDataIsOneCellWideAndHigh() {
        assertThat(new OverlayActionData())
                .extracting(OverlayActionData::getWidth, OverlayActionData::getHeight).containsExactly(1, 1);
    }

    @Test
    void overlay_keepsTheAreaThePictureAndTheId() {
        OverlayActionData data = new OverlayActionData();
        data.setX(3);
        data.setY(4);
        data.setWidth(2);
        data.setHeight(5);
        data.setPictureId("door-open");

        OverlayAction result = (OverlayAction) map(data);

        assertThat(result.getX()).isEqualTo(3);
        assertThat(result.getY()).isEqualTo(4);
        assertThat(result.getWidth()).isEqualTo(2);
        assertThat(result.getHeight()).isEqualTo(5);
        assertThat(result.getPictureId()).isEqualTo("door-open");
        assertThat(result.getId()).isEqualTo("id");
    }

    @Test
    void play_keepsSoundIdAndTimes() {
        PlayActionData data = new PlayActionData();
        data.setSoundId("sound-1");
        data.setTimes(3);

        PlayAction action = (PlayAction) map(data);

        assertThat(action.getSoundId()).isEqualTo("sound-1");
        assertThat(action.getTimes()).isEqualTo(3);
    }

    @Test
    void play_withNullSoundId_stillBuildsAnAction() {
        PlayAction action = (PlayAction) map(new PlayActionData());

        assertThat(action.getSoundId()).isNull();
        assertThat(action.getTimes()).isNull();
    }

    @Test
    void ink_isMapped() {
        InkActionData data = new InkActionData();
        data.setColour("#FF0000");

        map(data).execute();

        assertThat(run.game().getInk().hex()).isEqualTo("#FF0000");
    }

    @Test
    void ink_withoutAColour_isDefault() {
        InkActionData data = new InkActionData();
        assertThat(((InkAction) map(data)).getInk()).isNull();
        data.setColour("DEFAULT");
        assertThat(((InkAction) map(data)).getInk()).isNull();
    }

    @Test
    void ink_withABrokenColour_isRefused() {
        InkActionData data = new InkActionData();
        data.setColour("red; background:url(x)");

        assertThatThrownBy(() -> map(data)).isInstanceOf(ConfigurationException.class);
    }

    @Test
    void paper_isMapped() {
        PaperActionData data = new PaperActionData();
        data.setColour("#0000FF");

        map(data).execute();

        assertThat(run.game().getPaper().hex()).isEqualTo("#0000FF");
    }

    @Test
    void paper_withoutAColour_isDefault() {
        PaperActionData data = new PaperActionData();
        assertThat(((PaperAction) map(data)).getPaper()).isNull();
        data.setColour("DEFAULT");
        assertThat(((PaperAction) map(data)).getPaper()).isNull();
    }

    @Test
    void paper_withABrokenColour_isRefused() {
        PaperActionData data = new PaperActionData();
        data.setColour("nonsense");

        assertThatThrownBy(() -> map(data)).isInstanceOf(ConfigurationException.class);
    }
}
