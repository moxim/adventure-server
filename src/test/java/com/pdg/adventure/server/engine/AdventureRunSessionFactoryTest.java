package com.pdg.adventure.server.engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureMode;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.SystemMessageData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.server.Adventure;
import com.pdg.adventure.server.engine.AdventureRunSession.RunResult;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.mapper.AdventureMapper;
import com.pdg.adventure.server.mapper.WorkflowMapper;
import com.pdg.adventure.server.storage.message.MessagesHolder;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.support.VariableProvider;
import com.pdg.adventure.server.testhelper.StandardResponses;
import com.pdg.adventure.server.tangible.Item;
import com.pdg.adventure.server.vocabulary.Vocabulary;

@ExtendWith(MockitoExtension.class)
class AdventureRunSessionFactoryTest {

    @Mock
    private AdventureService adventureService;

    @Mock
    private AdventureMapper adventureMapper;

    @Mock
    private WorkflowMapper workflowMapper;

    @Mock
    private Location startLocation;

    private ActiveRun activeRun;
    private AdventureRunSessionFactory factory;
    private AdventureRunSession lastSession;

    @BeforeEach
    void setUp() {
        lenient().doAnswer(invocation -> {
            // Stands in for the adventure's own vocabulary and response table, which the mocked mappers don't load.
            RunContext run = invocation.getArgument(2);
            StandardResponses.registerWords(run.vocabulary());
            StandardResponses.register(invocation.getArgument(1), run.game());
            return null;
        }).when(workflowMapper).populate(any(), any(), any());
        activeRun = new ActiveRun();
        factory = new AdventureRunSessionFactory(adventureService, new RunLoader(adventureMapper, workflowMapper),
                                                  activeRun);
    }

    @Test
    void start_successfulLoad_returnsASessionThatCanPlayTheOpeningRoom() {
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");

        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        // "look" resolves through getLookDescription() (see LookAction), not
        // getLongDescription() - stub it so the mocked Location doesn't return null.
        when(startLocation.getLookDescription())
                .thenReturn(new Location.LocationDescription("A grand throne room.", null));
        // Precompute the stubbed return value before opening when(...): calling a mock (getId()
        // etc., inside adventureBoundTo) while a when(...) stubbing is still "armed" waiting for
        // its thenReturn() throws UnfinishedStubbingException.
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        mapsTo(adventureData, adventure);

        AdventureRunSession session = start(adventureData, new RunOwner("player-1"));
        RunResult result = session.submit("look");

        assertThat(result.gameOver()).isFalse();
        assertThat(result.lines()).singleElement().asString().contains("A grand throne room.");
    }

    @Test
    void start_thenInventory_includesTheGenericCarryHeaderMessage() {
        // RunLoader fills a run's messages only from the adventure's own
        // persisted messages - without also re-seeding this generic, adventure-independent id,
        // the header silently disappears (WearAction/RemoveAction/CreateAction/MoveItemAction/
        // DestroyAction go further and throw NPE, since they call .formatted() on the result).
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        mapsTo(adventureData, adventure);

        AdventureRunSession session = start(adventureData, new RunOwner("player-1"));
        RunResult result = session.submit("inventory");

        // The header and the contents come back as one text, as the Inventory action returns them together.
        assertThat(String.join("\n", result.lines())).contains(SystemMessageKey.SM9.defaultText());
    }

    @Test
    void start_lookThenUnrelatedCommand_picturePersistsAcrossTheUnrelatedCommand() {
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        when(startLocation.getLookDescription())
                .thenReturn(new Location.LocationDescription("A grand throne room.", "pic-1"));
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        mapsTo(adventureData, adventure);

        AdventureRunSession session = start(adventureData, new RunOwner("player-1"));
        session.submit("look");
        assertThat(run().game().getCurrentPictureId()).isEqualTo("pic-1");

        session.submit("inventory");
        assertThat(run().game().getCurrentPictureId()).isEqualTo("pic-1");
    }

    @Test
    void start_compoundCommand_runsBothSubCommandsThroughTheAdventuresVocabulary() {
        // This is the browser/"Run Adventure" entry point: a conjunction from the adventure's vocabulary
        // must split the line.
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        // "describe" resolves through getLookDescription() (see LookAction), not
        // getLongDescription() - stub it so the mocked Location doesn't return null.
        when(startLocation.getLookDescription())
                .thenReturn(new Location.LocationDescription("A grand throne room.", null));
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        mapsTo(adventureData, adventure);

        AdventureRunSession session = start(adventureData, new RunOwner("player-1"));
        RunResult result = session.submit("describe and inventory");

        assertThat(result.lines()).anySatisfy(line -> assertThat(line).contains("A grand throne room."));
        assertThat(result.lines()).anySatisfy(line -> assertThat(line).contains(SystemMessageKey.SM9.defaultText()));
    }

    @Test
    void start_seedsTheSaveAndLoadSlotNumbersAsNouns_andNothingElse() {
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        mapsTo(adventureData, adventure);
        // The populate stub stands in for the author's vocabulary; take it out to see only what the engine seeds.
        lenient().doNothing().when(workflowMapper).populate(any(), any(), any());

        start(adventureData, new RunOwner("player-1"));

        assertThat(run().vocabulary().getWords()).extracting(Word::getText)
                .containsExactlyInAnyOrder("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
        assertThat(run().vocabulary().getType("3")).isEqualTo(Word.Type.NOUN);
    }

    @Test
    void unknownAdventureIsNotRunnable() {
        when(adventureService.findAdventureById("missing-adv")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> factory.start("missing-adv", new RunOwner("player-1")))
                .isInstanceOf(AdventureNotRunnableException.class)
                .hasMessage("Adventure 'missing-adv' could not be loaded to run — check it has at least one location.");
    }

    private AdventureData startableAdventure() {
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        mapsTo(adventureData, adventure);
        return adventureData;
    }

    @Test
    void start_whileAnotherRunIsActive_throwsAndNeverTouchesTheEngineAgain() {
        AdventureData adventureData = startableAdventure();
        start(adventureData, new RunOwner("player-1"));

        assertThatThrownBy(() -> start(adventureData, new RunOwner("player-1")))
                .isInstanceOf(RunAlreadyActiveException.class);

        verify(adventureMapper, times(1)).mapToBO(eq(adventureData), any());
    }

    @Test
    void start_afterTheOwnerIsGone_succeeds() {
        AdventureData adventureData = startableAdventure();
        RunOwner first = new RunOwner("player-1");
        start(adventureData, first);
        first.markGone();

        AdventureRunSession second = start(adventureData, new RunOwner("player-1"));

        assertThat(second.isGameOver()).isFalse();
        verify(adventureMapper, times(2)).mapToBO(eq(adventureData), any());
    }

    @Test
    void start_afterTheRunEnded_succeeds() {
        AdventureData adventureData = startableAdventure();
        AdventureRunSession first = start(adventureData, new RunOwner("player-1"));
        first.submit("quit");

        AdventureRunSession second = start(adventureData, new RunOwner("player-1"));

        assertThat(second.isGameOver()).isFalse();
    }

    @Test
    void startReplacingActive_supersedesTheOldSession() {
        AdventureData adventureData = startableAdventure();
        AdventureRunSession old = start(adventureData, new RunOwner("player-1"));

        AdventureRunSession replacement = startReplacing(adventureData, new RunOwner("player-1"));
        RunResult oldResult = old.submit("look");

        assertThat(oldResult.gameOver()).isTrue();
        assertThat(oldResult.lines()).containsExactly(AdventureRunSession.ENDED_ELSEWHERE_TEXT);
        assertThat(replacement.isGameOver()).isFalse();
    }

    @Test
    void start_beginsAtTurnZero_andEachCommandTheSessionUnderstandsIsOneTurn() {
        AdventureData adventureData = startableAdventure();

        AdventureRunSession session = start(adventureData, new RunOwner("player-1"));
        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.TURNS_VARIABLE_NAME, 0);

        session.submit("help"); // not "look": that needs a stubbed location, and an error would end the session
        session.submit("help");

        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.TURNS_VARIABLE_NAME, 2);
    }

    @Test
    void start_leavesThePromptToChance_andAReplacingRunStartsThatWayAgain() {
        AdventureData adventureData = startableAdventure();
        AdventureRunSession old = start(adventureData, new RunOwner("player-1"));
        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.PROMPT_VARIABLE_NAME, 0);
        run().variables().set(VariableProvider.PROMPT_VARIABLE_NAME, 4);

        startReplacing(adventureData, new RunOwner("player-1"));

        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.PROMPT_VARIABLE_NAME, 0);
    }

    @Test
    void start_switchesTheTimeoutOff_whateverTheLastRunLeft() {
        AdventureData adventureData = startableAdventure();
        start(adventureData, new RunOwner("player-1"));
        run().variables().set(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 7);
        run().variables().set(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, 7);

        startReplacing(adventureData, new RunOwner("player-1"));

        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.TIMEOUT_SECONDS_VARIABLE_NAME, 0)
                                                   .containsEntry(VariableProvider.TIMEOUT_START_ONLY_VARIABLE_NAME, 0);
    }

    @Test
    void startReplacingActive_startsTheNewRunAtTurnZeroAgain() {
        AdventureData adventureData = startableAdventure();
        AdventureRunSession old = start(adventureData, new RunOwner("player-1"));
        old.submit("help");
        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.TURNS_VARIABLE_NAME, 1);

        startReplacing(adventureData, new RunOwner("player-1"));

        assertThat(run().variables().getAllAsMap()).containsEntry(VariableProvider.TURNS_VARIABLE_NAME, 0);
    }

    @Test
    void release_byTheCurrentOwner_allowsANewStart_thatSeesNothingOfTheOldRun() {
        AdventureData adventureData = startableAdventure();
        RunOwner owner = new RunOwner("player-1");
        start(adventureData, owner);
        run().world().items().put("sword", mock(Item.class));
        run().game().setCurrentPictureId("pic-1");
        run().game().setPictureMode(PictureMode.OFF);

        factory.release(owner);
        AdventureRunSession next = start(adventureData, new RunOwner("player-1"));

        assertThat(next.isGameOver()).isFalse();
        assertThat(run().world().items()).doesNotContainKey("sword");
        assertThat(run().game().getCurrentPictureId()).isNull();
        assertThat(run().game().getPictureMode()).isEqualTo(PictureMode.DEFAULT);
    }

    @Test
    void aNewRunStartsWithoutTheOldRunsPendingSounds() {
        AdventureData adventureData = startableAdventure();
        RunOwner owner = new RunOwner("player-1");
        start(adventureData, owner);
        run().game().playSound("sound-1", 2);

        factory.release(owner);
        start(adventureData, new RunOwner("player-1"));

        assertThat(run().game().drainSoundInstructions()).isEmpty();
    }

    @Test
    void release_byAStaleOwner_keepsTheNewerRunsRegistries() {
        AdventureData adventureData = startableAdventure();
        RunOwner stale = new RunOwner("player-1");
        start(adventureData, stale);
        stale.markGone();
        start(adventureData, new RunOwner("player-1"));
        run().world().items().put("sword", mock(Item.class));

        factory.release(stale);

        assertThat(run().world().items()).containsKey("sword");
        assertThatThrownBy(() -> start(adventureData, new RunOwner("player-1")))
                .isInstanceOf(RunAlreadyActiveException.class);
    }

    @Test
    void start_bindsTheAdventuresSystemMessageOverridesIntoTheSession() {
        AdventureData adventureData = startableAdventure();
        adventureData.getSystemMessages().put("9", new SystemMessageData("9", "Carrying:"));

        AdventureRunSession session = start(adventureData, new RunOwner("player-1"));

        assertThat(session.runBound(SystemMessageKey.SM9::defaultText)).isEqualTo("Carrying:");
        assertThat(SystemMessageKey.SM9.defaultText()).isNotEqualTo("Carrying:");
    }

    @Test
    void start_hasTheOverridesBoundWhileTheAdventureIsMapped() {
        AdventureData adventureData = adventureWithOneLocation("adv-1", "loc-1");
        adventureData.getSystemMessages().put("9", new SystemMessageData("9", "Carrying:"));
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(adventureData));
        when(startLocation.getId()).thenReturn("loc-1");
        Adventure adventure = adventureBoundTo(startLocation, "loc-1");
        List<String> seenWhileMapping = new ArrayList<>();
        when(adventureMapper.mapToBO(eq(adventureData), any())).thenAnswer(invocation -> {
            seenWhileMapping.add(SystemMessageKey.SM9.defaultText());
            RunContext run = invocation.getArgument(1);
            run.world().add(startLocation);
            return adventure;
        });

        start(adventureData, new RunOwner("player-1"));

        assertThat(seenWhileMapping).containsExactly("Carrying:");
        assertThat(SystemMessageKey.SM9.defaultText()).isNotEqualTo("Carrying:");
    }

    @Test
    void start_putsTheRunIdentityOnTheContext() {
        AdventureData adventureData = startableAdventure();
        adventureData.setTitle("The Demo");
        adventureData.setBuilderVersion("1.2.3");

        start(adventureData, new RunOwner("player-7"));

        assertThat(run().game().getRunIdentity())
                .isEqualTo(new GameContext.RunIdentity("player-7", "adv-1", "The Demo", "1.2.3"));
    }

    @Test
    void startUsesTheLatestSavedVersion() {
        AdventureData saved = adventureWithOneLocation("adv-1", "loc-1");
        AdventureData changed = adventureWithOneLocation("adv-1", "loc-2");
        changed.setTitle("Renamed");
        Location newStart = mock(Location.class);
        when(newStart.getId()).thenReturn("loc-2");
        when(startLocation.getId()).thenReturn("loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(saved), Optional.of(changed));
        mapsTo(saved, adventureBoundTo(startLocation, "loc-1"));
        mapsTo(changed, adventureBoundTo(newStart, "loc-2"));
        RunOwner first = new RunOwner("player-1");
        start(saved, first);
        factory.release(first);

        start(saved, new RunOwner("player-1"));

        assertThat(run().game().getCurrentLocation()).isSameAs(newStart);
        assertThat(run().game().getRunIdentity().adventureTitle()).isEqualTo("Renamed");
    }

    @Test
    void twoRunsHaveSeparateWorlds() {
        AdventureRunSessionFactory othersFactory =
                new AdventureRunSessionFactory(adventureService, new RunLoader(adventureMapper, workflowMapper),
                                               new ActiveRun());
        AdventureData mine = adventureWithOneLocation("adv-1", "loc-1");
        AdventureData theirs = adventureWithOneLocation("adv-2", "loc-1");
        when(adventureService.findAdventureById("adv-1")).thenReturn(Optional.of(mine));
        when(adventureService.findAdventureById("adv-2")).thenReturn(Optional.of(theirs));
        when(startLocation.getId()).thenReturn("loc-1");
        Item lamp = itemWithId("lamp");
        Item rope = itemWithId("rope");
        mapsTo(mine, adventureBoundTo(startLocation, "loc-1"), lamp);
        mapsTo(theirs, adventureBoundTo(startLocation, "loc-1"), rope);

        RunContext myRun = factory.start("adv-1", new RunOwner("player-1")).run();
        RunContext theirRun = othersFactory.start("adv-2", new RunOwner("player-2")).run();
        myRun.world().items().remove("lamp");

        assertThat(myRun.world()).isNotSameAs(theirRun.world());
        assertThat(myRun.world().items()).isEmpty();
        assertThat(theirRun.world().items()).containsOnlyKeys("rope");
        assertThat(myRun.variables()).isNotSameAs(theirRun.variables());
        assertThat(myRun.game()).isNotSameAs(theirRun.game());
    }

    @Test
    void aLateReleaseAfterATakeoverLeavesTheNewRunIntact() {
        AdventureData adventureData = startableAdventure();
        RunOwner ownerA = new RunOwner("player-1");
        start(adventureData, ownerA);
        AdventureRunSession sessionB = startReplacing(adventureData, new RunOwner("player-1"));
        RunContext runB = sessionB.run();
        Location locationB = runB.game().getCurrentLocation();
        var pocketB = runB.game().getPocket();
        runB.variables().set("score", 3);

        factory.release(ownerA);

        assertThat(runB.game().getCurrentLocation()).isSameAs(locationB).isNotNull();
        assertThat(runB.game().getPocket()).isSameAs(pocketB);
        assertThat(runB.variables().getAllAsMap()).containsEntry("score", 3)
                                                  .containsEntry(VariableProvider.TURNS_VARIABLE_NAME, 0);
        assertThat(sessionB.isGameOver()).isFalse();
        assertThatThrownBy(() -> factory.start("adv-1", new RunOwner("player-1")))
                .isInstanceOf(RunAlreadyActiveException.class);
    }

    @Test
    void start_registersTheSlotNumbersOneToTenAsNouns() {
        AdventureData adventureData = startableAdventure();

        start(adventureData, new RunOwner("player-1"));

        for (int slot = 1; slot <= 10; slot++) {
            assertThat(run().vocabulary().getType(Integer.toString(slot))).isEqualTo(Word.Type.NOUN);
        }
    }

    private static AdventureData adventureWithOneLocation(String anAdventureId, String aLocationId) {
        AdventureData adventureData = new AdventureData();
        adventureData.setId(anAdventureId);
        adventureData.setCurrentLocationId(aLocationId);
        LocationData locationData = new LocationData();
        locationData.setId(aLocationId);
        adventureData.getLocationData().put(aLocationId, locationData);
        adventureData.setVocabularyData(new VocabularyData());
        return adventureData;
    }

    private static Adventure adventureBoundTo(Location aStartLocation, String aStartLocationId) {
        Adventure adventure = new Adventure(null, null, null);
        adventure.setCurrentLocationId(aStartLocationId);
        adventure.setLocations(List.of(aStartLocation));
        return adventure;
    }

    @Test
    void aTakeoverStartsWithNoneOfTheOldRunsVariablesOrPicture() {
        AdventureData adventureData = startableAdventure();
        start(adventureData, new RunOwner("player-1"));
        run().variables().set("score", 10);
        run().game().setCurrentPictureId("pic-old");
        run().game().setPictureMode(PictureMode.OFF);

        startReplacing(adventureData, new RunOwner("player-1"));

        assertThat(run().variables().isDefined("score")).isFalse();
        assertThat(run().game().getCurrentPictureId()).isNull();
        assertThat(run().game().getPictureMode()).isEqualTo(PictureMode.DEFAULT);
    }

    private AdventureRunSession start(AdventureData anAdventureData, RunOwner anOwner) {
        lastSession = factory.start(anAdventureData.getId(), anOwner);
        return lastSession;
    }

    private AdventureRunSession startReplacing(AdventureData anAdventureData, RunOwner anOwner) {
        lastSession = factory.startReplacingActive(anAdventureData.getId(), anOwner);
        return lastSession;
    }

    /** The run of the session last started here. */
    private RunContext run() {
        return lastSession.run();
    }

    /** Stubs the mapper as the real one behaves: the adventure's locations and items land in the run's world. */
    private void mapsTo(AdventureData anAdventureData, Adventure anAdventure, Item... someItems) {
        when(adventureMapper.mapToBO(same(anAdventureData), any())).thenAnswer(invocation -> {
            RunContext run = invocation.getArgument(1);
            anAdventure.getLocations().forEach(run.world()::add);
            for (Item item : someItems) {
                run.world().add(item);
            }
            return anAdventure;
        });
    }

    private static Item itemWithId(String anId) {
        Item item = mock(Item.class);
        when(item.getId()).thenReturn(anId);
        return item;
    }
}
