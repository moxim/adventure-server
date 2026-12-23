package com.pdg.adventure.view.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.MessageData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.PictureMode;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.action.AbilityActionData;
import com.pdg.adventure.model.action.*;

class PreconditionActionFormatterActionsTest {

    private final AdventureData adventureData = new AdventureData();
    private final PreconditionActionFormatter formatter = new PreconditionActionFormatter(adventureData);

    @Test
    void saveGame() {
        assertThat(formatter.formatAction(new SaveGameActionData())).isEqualTo("SAVE");
    }

    @Test
    void loadGame() {
        assertThat(formatter.formatAction(new LoadGameActionData())).isEqualTo("LOAD");
    }

    @Test
    void call_namesTheTable() {
        SubWorkflowData table = new SubWorkflowData();
        table.setId("table-1");
        table.setName("wizard moves");
        adventureData.getWorkflowData().getSubWorkflows().add(table);
        CallActionData a = new CallActionData();
        a.setSubWorkflowId("table-1");

        assertThat(new PreconditionActionFormatter(adventureData).formatAction(a)).isEqualTo("CALL wizard moves");
    }

    @Test
    void call_withoutATable_orWithAnUnknownOne_showsAQuestionMark() {
        CallActionData unknown = new CallActionData();
        unknown.setSubWorkflowId("gone");

        assertThat(formatter.formatAction(new CallActionData())).isEqualTo("CALL ?");
        assertThat(formatter.formatAction(unknown)).isEqualTo("CALL ?");
    }

    @Test
    void setVariable() {
        assertThat(formatter.formatAction(new SetVariableActionData("b_fill", 1))).isEqualTo("SETVAR b_fill = 1");
    }

    @Test
    void incrementVariable() {
        IncrementVariableActionData a = new IncrementVariableActionData();
        a.setVariableName("score");
        a.setValue(2);
        assertThat(formatter.formatAction(a)).isEqualTo("INCVAR score += 2");
    }

    @Test
    void decrementVariable() {
        DecrementVariableActionData a = new DecrementVariableActionData();
        a.setVariableName("score");
        a.setValue(1);
        assertThat(formatter.formatAction(a)).isEqualTo("DECVAR score -= 1");
    }

    @Test
    void mes_isShownToTheAuthorAsMsg() {
        MesActionData a = new MesActionData();
        a.setMessageId("no-such-message");
        assertThat(formatter.formatAction(a)).startsWith("MSG ");
    }

    @Test
    void print() {
        PrintActionData a = new PrintActionData();
        a.setVariableName("score");
        assertThat(formatter.formatAction(a)).isEqualTo("PRINT score");
    }

    @Test
    void random() {
        RandomActionData a = new RandomActionData();
        a.setVariableName("dice");
        assertThat(formatter.formatAction(a)).isEqualTo("RANDOM -> dice");
    }

    @Test
    void listAt_namesThePocket() {
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.setId("pocket-1");
        adventureData.setPlayerPocket(pocket);
        ListAtActionData a = new ListAtActionData();
        a.setContainerId("pocket-1");

        assertThat(new PreconditionActionFormatter(adventureData).formatAction(a)).isEqualTo("LISTAT pocket");
    }

    @Test
    void doAll() {
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.setId("pocket-1");
        adventureData.setPlayerPocket(pocket);
        PreconditionActionFormatter withPocket = new PreconditionActionFormatter(adventureData);

        assertThat(List.of(DoAllScope.values())).extracting(scope -> withPocket.formatAction(doAll(scope, "pocket-1")))
                .containsExactly("DO ALL here", "DO ALL carried", "DO ALL wearable", "DO ALL worn", "DO ALL in pocket");
        assertThat(formatter.formatAction(doAll(DoAllScope.INSIDE, null))).isEqualTo("DO ALL in ?");
    }

    @Test
    void doAll_namesTheItemThatHoldsTheThings() {
        ItemContainerData bag = new ItemContainerData("bag");
        bag.setId("bag-1");
        bag.getDescriptionData().setShortDescription("a leather bag");
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.getItems().add(bag);
        adventureData.setPlayerPocket(pocket);

        assertThat(new PreconditionActionFormatter(adventureData).formatAction(doAll(DoAllScope.INSIDE, "bag-1")))
                .startsWith("DO ALL in ").contains("bag").doesNotContain("Contents of");
    }

    private static DoAllActionData doAll(DoAllScope aScope, String aContainerId) {
        DoAllActionData data = new DoAllActionData();
        data.setScope(aScope);
        data.setContainerId(aContainerId);
        return data;
    }

    @Test
    void listAt_withoutAContainer_showsAQuestionMark() {
        assertThat(formatter.formatAction(new ListAtActionData())).isEqualTo("LISTAT ?");
    }

    @Test
    void overlay() {
        OverlayActionData a = new OverlayActionData();
        a.setX(3);
        a.setY(4);
        a.setWidth(2);
        a.setHeight(5);
        a.setPictureId("pic-1");
        PictureData picture = new PictureData();
        picture.setId("pic-1");
        picture.setName("Open door");
        adventureData.setPictureData(new java.util.HashMap<>(java.util.Map.of("pic-1", picture)));

        assertThat(new PreconditionActionFormatter(adventureData).formatAction(a))
                .isEqualTo("OVERLAY 3 4 2 5 Open door");
    }

    @Test
    void overlay_withoutData_showsQuestionMarksAndTheDefaultSize() {
        assertThat(formatter.formatAction(new OverlayActionData())).isEqualTo("OVERLAY ? ? 1 1 ?");
    }

    @Test
    void clickMode() {
        ClickModeActionData a = new ClickModeActionData();
        assertThat(formatter.formatAction(a)).isEqualTo("CLICKMODE ?");

        a.setMode(ClickMode.ON);

        assertThat(formatter.formatAction(a)).isEqualTo("CLICKMODE ON");
    }

    @Test
    void pictureMode() {
        PictureModeActionData a = new PictureModeActionData();
        a.setMode(PictureMode.OFF);

        assertThat(formatter.formatAction(a)).isEqualTo("PICTUREMODE OFF");
    }

    @Test
    void pictureMode_withoutAMode_showsAQuestionMark() {
        assertThat(formatter.formatAction(new PictureModeActionData())).isEqualTo("PICTUREMODE ?");
    }

    @Test
    void newLine() {
        assertThat(formatter.formatAction(new NewLineActionData())).isEqualTo("NEWLINE");
    }

    @Test
    void sysMes() {
        SysMesActionData a = new SysMesActionData();
        a.setMessageKeyId("15");
        assertThat(formatter.formatAction(a)).isEqualTo("SYSMESS 15");
    }

    @Test
    void addVariable() {
        assertThat(formatter.formatAction(new AddVariableActionData("bonus", "score"))).isEqualTo("ADD bonus TO score");
    }

    @Test
    void subtractVariable() {
        assertThat(formatter.formatAction(new SubtractVariableActionData("cost", "score"))).isEqualTo("DEDUCT cost FROM score");
    }

    @Test
    void message() {
        MessageActionData a = new MessageActionData();
        a.setMessageId("cage_opened");
        assertThat(formatter.formatAction(a)).isEqualTo("MESSAGE cage_opened");
    }

    @Test
    void message_showsTheSummaryOfTheReferencedMessage() {
        MessageData message = new MessageData("Cage opens", "The cage swings open.");
        adventureData.getMessages().put(message.getId(), message);
        MessageActionData a = new MessageActionData();
        a.setMessageId(message.getId());
        assertThat(formatter.formatAction(a)).isEqualTo("MESSAGE Cage opens");
    }

    @Test
    void message_withBlankSummary_showsTheMessageId() {
        MessageData message = new MessageData(" ", "The cage swings open.");
        adventureData.getMessages().put(message.getId(), message);
        MessageActionData a = new MessageActionData();
        a.setMessageId(message.getId());
        assertThat(new PreconditionActionFormatter(adventureData).formatAction(a))
                .isEqualTo("MESSAGE " + message.getId());
    }

    @Test
    void create() {
        CreateActionData a = new CreateActionData();
        a.setThingId("chest");
        a.setContainerId("room");
        assertThat(formatter.formatAction(a)).isEqualTo("CREATE chest");
    }

    @Test
    void destroy() {
        DestroyActionData a = new DestroyActionData();
        a.setThingId("vase");
        assertThat(formatter.formatAction(a)).isEqualTo("DESTROY vase");
    }

    @Test
    void drop() {
        DropActionData a = new DropActionData();
        a.setThingId("key");
        assertThat(formatter.formatAction(a)).isEqualTo("DROP key");
    }

    @Test
    void take() {
        TakeActionData a = new TakeActionData();
        a.setThingId("coin");
        assertThat(formatter.formatAction(a)).isEqualTo("TAKE coin");
    }

    @Test
    void wear() {
        WearActionData a = new WearActionData();
        a.setThingId("cloak");
        assertThat(formatter.formatAction(a)).isEqualTo("WEAR cloak");
    }

    @Test
    void light() {
        LightActionData a = new LightActionData();
        a.setThingId("torch");
        a.setLumen(50);
        assertThat(formatter.formatAction(a)).isEqualTo("LIGHT torch 50");
    }

    @Test
    void remove() {
        RemoveActionData a = new RemoveActionData();
        a.setThingId("ring");
        assertThat(formatter.formatAction(a)).isEqualTo("REMOVE ring");
    }

    @Test
    void moveItem() {
        MoveItemActionData a = new MoveItemActionData();
        a.setThingId("apple");
        a.setDestinationId("basket");
        assertThat(formatter.formatAction(a)).isEqualTo("MOVE apple TO basket");
    }

    @Test
    void moveItem_toThePocket_namesThePocket() {
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.setId("pocket-1");
        adventureData.setPlayerPocket(pocket);
        MoveItemActionData a = new MoveItemActionData("apple", "pocket-1");

        assertThat(new PreconditionActionFormatter(adventureData).formatAction(a)).isEqualTo("MOVE apple TO pocket");
    }

    @Test
    void moveItem_ofTheTypedItem_showsTheWildcard() {
        MoveItemActionData a = new MoveItemActionData(null, "basket");
        a.setTypedItem(true);
        assertThat(formatter.formatAction(a)).isEqualTo("MOVE ~ TO basket");
    }

    @Test
    void destroyAndLight_ofTheTypedItem_showTheWildcard() {
        DestroyActionData d = new DestroyActionData();
        d.setTypedItem(true);
        LightActionData l = new LightActionData();
        l.setTypedItem(true);
        l.setLumen(50);
        assertThat(formatter.formatAction(d)).isEqualTo("DESTROY ~");
        assertThat(formatter.formatAction(l)).isEqualTo("LIGHT ~ 50");
    }

    @Test
    void movePlayer() {
        MovePlayerActionData a = new MovePlayerActionData();
        a.setLocationId("cave");
        assertThat(formatter.formatAction(a)).isEqualTo("MOVE PLAYER TO cave");
    }

    @Test
    void describe() {
        DescribeActionData a = new DescribeActionData();
        a.setTargetId("sign");
        assertThat(formatter.formatAction(a)).isEqualTo("DESCRIBE sign");
    }

    @Test
    void play_showsTheSoundNameAndTheCount() {
        AdventureData adventure = new AdventureData();
        SoundData sound = new SoundData();
        sound.setId("snd-1");
        sound.setName("pirate_bay");
        adventure.getSoundData().put(sound.getId(), sound);
        PlayActionData a = new PlayActionData();
        a.setSoundId("snd-1");
        a.setTimes(2);

        assertThat(new PreconditionActionFormatter(adventure).formatAction(a)).isEqualTo("PLAY pirate_bay 2");
    }

    @Test
    void play_withAnUnknownSound_showsAQuestionMark() {
        PlayActionData a = new PlayActionData();
        a.setSoundId("gone");
        a.setTimes(0);

        assertThat(new PreconditionActionFormatter(new AdventureData()).formatAction(a)).isEqualTo("PLAY ? 0");
    }

    @Test
    void ability_showsMaxWeightThenMaxObjects() {
        AbilityActionData a = new AbilityActionData();
        a.setMaxWeight(20);
        a.setMaxItems(5);

        assertThat(formatter.formatAction(a)).isEqualTo("ABILITY 20 5");
    }

    @Test
    void ability_withMissingValues_showsQuestionMarks() {
        assertThat(formatter.formatAction(new AbilityActionData())).isEqualTo("ABILITY ? ?");
    }

    @Test
    void inventory() {
        assertThat(formatter.formatAction(new InventoryActionData())).isEqualTo("INVENTORY");
    }

    @Test
    void diagnoseVariable() {
        DiagnoseVariableActionData pv = new DiagnoseVariableActionData();
        pv.setVariableName("VISITED");
        assertThat(formatter.formatAction(pv)).isEqualTo("DIAGNOSE_VAR VISITED");
    }

    @Test
    void diagnoseVariables() {
        assertThat(formatter.formatAction(new DiagnoseVariablesActionData())).isEqualTo("DIAGNOSE_VARS");
    }

    @Test
    void time() {
        com.pdg.adventure.model.action.TimeActionData a = new com.pdg.adventure.model.action.TimeActionData();
        a.setSeconds(20);

        assertThat(formatter.formatAction(a)).isEqualTo("TIME 20");

        a.setOnlyWhileNothingTyped(true);
        assertThat(formatter.formatAction(a)).isEqualTo("TIME 20 (nothing typed)");
    }

    @Test
    void time_withoutSeconds_showsAQuestionMark() {
        assertThat(formatter.formatAction(new com.pdg.adventure.model.action.TimeActionData())).isEqualTo("TIME ?");
    }

    @Test
    void turns() {
        assertThat(formatter.formatAction(new TurnsActionData())).isEqualTo("TURNS");
    }

    @Test
    void look() {
        assertThat(formatter.formatAction(new LookActionData())).isEqualTo("LOOK");
    }

    @Test
    void examine() {
        assertThat(formatter.formatAction(new ExamineActionData())).isEqualTo("EXAMINE");
    }

    @Test
    void quit() {
        assertThat(formatter.formatAction(new QuitActionData())).isEqualTo("QUIT");
    }

    @Test
    void breakAction() {
        assertThat(formatter.formatAction(new BreakActionData())).isEqualTo("BREAK");
    }

    @Test
    void nullActionIsRenderedSafely() {
        assertThat(formatter.formatAction(null)).isEqualTo("?");
    }

    @Test
    void formatActionsReturnsOneLinePerEntry() {
        MessageActionData m = new MessageActionData();
        m.setMessageId("dragon_fight");
        assertThat(formatter.formatActions(List.of(m, new QuitActionData())))
                .containsExactly("MESSAGE dragon_fight", "QUIT");
    }

    @Test
    void formatActionsHandlesNullList() {
        assertThat(formatter.formatActions(null)).isEmpty();
    }

    @Test
    void aMissingItemReference_doesNotStopTheCommandListsFromBeingFormatted() {
        VocabularyData vocabulary = new VocabularyData();
        AdventureData adventure = TestSupporter.createAdventure("adv-1", vocabulary,
                TestSupporter.createLocation("loc-1", null, TestSupporter.createItem("item-1", "key", vocabulary)));
        adventure.getPlayerPocket().getItems().add(null);

        assertThatCode(() -> new PreconditionActionFormatter(adventure)).doesNotThrowAnyException();
    }

    @Test
    void autoTake2_namesThePlace() {
        ItemContainerData bag = new ItemContainerData("bag");
        bag.setId("bag-1");
        bag.getDescriptionData().setShortDescription("a leather bag");
        ItemContainerData pocket = new ItemContainerData("player-pocket");
        pocket.setId("pocket-1");
        pocket.getItems().add(bag);
        adventureData.setPlayerPocket(pocket);
        PreconditionActionFormatter withPocket = new PreconditionActionFormatter(adventureData);

        assertThat(withPocket.formatAction(autoTake2("pocket-1"))).isEqualTo("AUTOTAKE2 pocket");
        assertThat(withPocket.formatAction(autoTake2("bag-1")))
                .startsWith("AUTOTAKE2 ").contains("bag").doesNotContain("Contents of");
        assertThat(withPocket.formatAction(autoTake2(null))).isEqualTo("AUTOTAKE2 ?");
    }

    private static AutoTake2ActionData autoTake2(String aContainerId) {
        AutoTake2ActionData data = new AutoTake2ActionData();
        data.setContainerId(aContainerId);
        return data;
    }

    @Test
    void ink_showsTheName_theHexValue_orDefault() {
        InkActionData ink = new InkActionData();
        assertThat(formatter.formatAction(ink)).isEqualTo("INK ?");
        ink.setColour("DEFAULT");
        assertThat(formatter.formatAction(ink)).isEqualTo("INK DEFAULT");
        ink.setColour("#FF0000");
        assertThat(formatter.formatAction(ink)).isEqualTo("INK RED");
    }

    @Test
    void paper_showsTheHexValueOfAColourWithoutAName() {
        PaperActionData paper = new PaperActionData();
        paper.setColour("#1A2B3C");
        assertThat(formatter.formatAction(paper)).isEqualTo("PAPER #1A2B3C");
    }
}
