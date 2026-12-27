package com.pdg.adventure.view.adventure;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ComponentTester;
import com.vaadin.browserless.ExecutedJavaScript;
import com.vaadin.flow.component.html.Image;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.server.VaadinSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.engine.AdventureRunSession;
import com.pdg.adventure.server.engine.AdventureRunSession.RunResult;
import com.pdg.adventure.server.engine.AdventureRunSessionFactory;
import com.pdg.adventure.server.engine.FontMarkup;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.engine.InputTimeout;
import com.pdg.adventure.server.engine.RunAlreadyActiveException;
import com.pdg.adventure.server.engine.RunOwner;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.engine.World;
import com.pdg.adventure.support.ExpectedLogErrors;
import com.pdg.adventure.support.TestRuns;
import com.pdg.adventure.view.player.PlayerLibraryView;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.PictureGrid;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.server.testhelper.TestSupporter;

class AdventureRunViewTest extends BrowserlessTest {

    // the cell in the middle of the picture, and the one under a click at 50 of 200 across, 75 of 100 down
    private static final int MIDDLE = PictureGrid.SIZE / 2;
    private static final int COLUMN_AT_50 = 50 * PictureGrid.SIZE / 200;
    private static final int ROW_AT_75 = 75 * PictureGrid.SIZE / 100;
    private static final double CELL_PERCENT = 100.0 / PictureGrid.SIZE;

    private AdventureRunSessionFactory sessionFactory;
    private AdventureAccessService accessService;
    private AdventureRunSession session;
    private GameContext gameContext;
    private AdventureData adventureData;
    private AdventureRunView view;

    @BeforeEach
    void setUp() {
        sessionFactory = mock(AdventureRunSessionFactory.class);
        accessService = mock(AdventureAccessService.class);
        session = mock(AdventureRunSession.class);
        when(session.acceptsClicks()).thenReturn(true);
        gameContext = mock(GameContext.class);

        adventureData = new AdventureData();
        adventureData.setId("adv-1");
        adventureData.setTitle("The Demo");

        com.pdg.adventure.model.PictureData picture = new com.pdg.adventure.model.PictureData();
        picture.setId("pic-1");
        picture.setContentType("image/png");
        picture.setPictureContent(TestSupporter.pictureContent("content-" + picture.getId(), new byte[] {1, 2, 3}));
        java.util.HashMap<String, com.pdg.adventure.model.PictureData> pictures = new java.util.HashMap<>();
        pictures.put(picture.getId(), picture);
        adventureData.setPictureData(pictures);

        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        view = new AdventureRunView(sessionFactory, accessService);
        UI.getCurrent().add(view);
    }

    // beforeEnter() now renders the opening room by directly executing a MovePlayerAction into
    // the session's current (start) location - not by submitting "look" through session.submit()
    // as before. Stubs that chain: session.getGameContext() -> a mocked GameContext whose
    // getCurrentLocation() returns a mocked Location with the given arrival description, and an
    // empty-message runWorkflowOne() so MovePlayerAction.execute() doesn't NPE or append
    // anything extra.
    private void stubOpeningRoom(String description) {
        stubOpeningRoom(description, null);
    }

    private void stubOpeningRoom(String description, String pictureId) {
        com.pdg.adventure.server.location.Location startLocation =
                mock(com.pdg.adventure.server.location.Location.class);
        when(startLocation.getArrivalDescription())
                .thenReturn(new com.pdg.adventure.server.location.Location.LocationDescription(description, pictureId));
        when(gameContext.getCurrentLocation()).thenReturn(startLocation);
        when(gameContext.runWorkflowOne()).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS));
        when(gameContext.getCurrentPictureId()).thenReturn(pictureId);
        when(session.getGameContext()).thenReturn(gameContext);
        lenient().when(session.run()).thenReturn(TestRuns.with(new World(), gameContext));
        when(session.runBound(any())).thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(0)).get());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /** Collects what the run view logs, until the returned appender is detached again by the caller. */
    private static ListAppender<ILoggingEvent> captureLog() {
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        ((ch.qos.logback.classic.Logger) LoggerFactory.getLogger(AdventureRunView.class)).addAppender(appender);
        return appender;
    }

    private static void releaseLog(ListAppender<ILoggingEvent> anAppender) {
        ((ch.qos.logback.classic.Logger) LoggerFactory.getLogger(AdventureRunView.class)).detachAppender(anAppender);
    }

    private static void assertLoggedOnce(ListAppender<ILoggingEvent> anAppender) {
        assertThat(anAppender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy().getMessage()).isEqualTo("boom");
        });
    }

    private BeforeEnterEvent eventFor(String path) {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location(path));
        when(event.getRouteParameters()).thenReturn(new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId())));
        when(accessService.findAdventureById(eq(adventureData.getId()), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        when(accessService.findEditableAdventureById(eq(adventureData.getId()), any(UserData.class)))
                .thenReturn(Optional.of(adventureData));
        return event;
    }

    private void enterViaAuthorRoute() {
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        view.beforeEnter(eventFor("author/adventures/adv-1/test"));
    }

    @Test
    void beforeEnter_rendersTheOpeningRoomDescription() {
        stubOpeningRoom("A grand throne room.");

        enterViaAuthorRoute();

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.");
    }

    @Test
    void submittingAMessage_echoesThePlayersInput_thenAppendsTheEngineResponse() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("go north")).thenReturn(new RunResult(List.of("You head north."), false));

        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("go north");

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.", "go north", "You head north.");
    }

    @Test
    void thePromptIsTheLastLineOfTheOpeningRoom() {
        stubOpeningRoom("A grand throne room.");
        when(session.prompt()).thenReturn("What now?");

        enterViaAuthorRoute();

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.\nWhat now?");
    }

    @Test
    void thePromptIsTheLastLineOfEveryTurn() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("go north")).thenReturn(new RunResult(List.of("You head north."), false, "What next?"));

        test(find(MessageInput.class, view).single()).send("go north");

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.", "go north", "You head north.\nWhat next?");
    }

    @Test
    void whenTheGameEnds_noPromptIsShown() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("quit")).thenReturn(new RunResult(List.of("Bye."), true, ""));

        test(find(MessageInput.class, view).single()).send("quit");

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.", "quit", "Bye.");
    }

    @Test
    void multipleNarratorLinesFromOneTurn_arePooledIntoASingleMessageListItem() {
        // The opening room is now rendered directly via MovePlayerAction, not via session.submit(),
        // so the multi-line-pooling behavior (renderNarratorLines joining several lines into one
        // MessageListItem) is exercised here through a regular submitted turn instead.
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("look")).thenReturn(
                new RunResult(List.of(SystemMessageKey.SM9.defaultText(), "a rusty key"), false));

        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("look");

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.", "look",
                                  SystemMessageKey.SM9.defaultText() + "\na rusty key");
    }

    // Mirrors production order: beforeEnter runs before the view is attached, so the conflict dialog is
    // opened from onAttach.
    private AdventureRunView enterWhileAnotherRunIsActive() {
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenThrow(new RunAlreadyActiveException());
        AdventureRunView conflicted = new AdventureRunView(sessionFactory, accessService);
        conflicted.beforeEnter(eventFor("author/adventures/adv-1/test"));
        UI.getCurrent().add(conflicted);
        return conflicted;
    }

    @Test
    void beforeEnter_whenAnotherRunIsActive_disablesInputAndOffersTheTakeover() {
        AdventureRunView conflicted = enterWhileAnotherRunIsActive();

        assertThat(find(MessageInput.class, conflicted).single().isEnabled()).isFalse();
        ConfirmDialog dialog = find(ConfirmDialog.class).single();
        assertThat(test(dialog).getText()).contains("another tab");
    }

    @Test
    void confirmingTheTakeover_startsReplacingTheActiveRun_andRendersTheOpeningRoom() {
        stubOpeningRoom("A grand throne room.");
        when(sessionFactory.startReplacingActive(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        AdventureRunView conflicted = enterWhileAnotherRunIsActive();

        test(find(ConfirmDialog.class).single()).confirm();

        verify(sessionFactory).startReplacingActive(eq(adventureData.getId()), any(RunOwner.class));
        MessageList messageList = find(MessageList.class, conflicted).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.");
        assertThat(find(MessageInput.class, conflicted).single().isEnabled()).isTrue();
    }

    @Test
    void theOpeningRoom_isRenderedThroughTheSessionsBoundEntryPoint() {
        stubOpeningRoom("A grand throne room.");

        enterViaAuthorRoute();

        verify(session).runBound(any());
    }

    @Test
    void detachingTheView_releasesItsRun() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();

        UI.getCurrent().remove(view);

        verify(sessionFactory).release(any(RunOwner.class));
    }

    @Test
    void enteringAgainOnTheSameViewInstance_releasesItsOwnRunBeforeStartingAnew() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();

        view.beforeEnter(eventFor("author/adventures/adv-1/test"));

        InOrder order = inOrder(sessionFactory);
        order.verify(sessionFactory).start(eq(adventureData.getId()), any(RunOwner.class));
        order.verify(sessionFactory).release(any(RunOwner.class));
        order.verify(sessionFactory).start(eq(adventureData.getId()), any(RunOwner.class));
    }

    @Test
    void aConflictOnAnAlreadyAttachedView_opensTheDialogImmediately() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenThrow(new RunAlreadyActiveException());

        view.beforeEnter(eventFor("author/adventures/adv-1/test"));

        assertThat(find(ConfirmDialog.class).exists()).isTrue();
        assertThat(find(MessageInput.class, view).single().isEnabled()).isFalse();
    }

    @Test
    void detachingTheView_whileTheVaadinSessionIsClosing_doesNotTouchTheSessionScopedRelease() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        // Vaadin closes the session before it detaches the UIs; resolving a session-scoped bean (which
        // sessionFactory.release does through ActiveRun) then throws "Current VaadinSession is not open".
        VaadinSession.getCurrent().close();

        assertThat(view.isAttached()).isFalse();
        verify(sessionFactory, never()).release(any(RunOwner.class));
    }

    @Test
    void enteringAgainAfterGameOver_reenablesTheInput_andStartsAFreshTranscript() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("quit")).thenReturn(new RunResult(List.of("Bye."), true));
        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("quit");
        assertThat(messageInput.isEnabled()).isFalse();

        view.beforeEnter(eventFor("author/adventures/adv-1/test"));

        assertThat(messageInput.isEnabled()).isTrue();
        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.");
    }

    private static boolean aFocusCallWasSentTo(MessageInput anInput, ExecutedJavaScript aCapture) {
        return aCapture.getExecutions(anInput).stream()
                       .anyMatch(execution -> execution.getExpression().contains("focus"));
    }

    @Test
    void confirmingTheTakeover_focusesTheMessageInput() {
        stubOpeningRoom("A grand throne room.");
        when(sessionFactory.startReplacingActive(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        AdventureRunView conflicted = enterWhileAnotherRunIsActive();
        MessageInput conflictedInput = find(MessageInput.class, conflicted).single();
        ExecutedJavaScript sentByTheTakeover = ExecutedJavaScript.capture();

        test(find(ConfirmDialog.class).single()).confirm();

        assertThat(aFocusCallWasSentTo(conflictedInput, sentByTheTakeover)).isTrue();
    }

    @Test
    void enteringAgainAfterGameOver_focusesTheMessageInput() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("quit")).thenReturn(new RunResult(List.of("Bye."), true));
        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("quit");
        ExecutedJavaScript sentByEntering = ExecutedJavaScript.capture();

        view.beforeEnter(eventFor("author/adventures/adv-1/test"));

        assertThat(aFocusCallWasSentTo(messageInput, sentByEntering)).isTrue();
    }

    @Test
    void gameOver_releasesTheRun() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("quit")).thenReturn(new RunResult(List.of(SystemMessageKey.SM14.defaultText()), true));

        test(find(MessageInput.class, view).single()).send("quit");

        verify(sessionFactory).release(any(RunOwner.class));
    }

    @Test
    void gameOver_disablesTheMessageInput() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("quit")).thenReturn(new RunResult(List.of(SystemMessageKey.SM14.defaultText()), true));

        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("quit");

        assertThat(messageInput.isEnabled()).isFalse();
    }

    @Test
    void beforeEnter_viaAuthorRoute_sessionCannotStart_forwardsToEditorWithAFlashMessage() {
        BeforeEnterEvent event = eventFor("author/adventures/adv-1/test");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenThrow(new IllegalStateException("no locations"));

        view.beforeEnter(event);

        verify(event).forwardTo(eq(AdventureEditorView.class), any(RouteParameters.class));
        FlashNotifier.showPending();
        Notification notification = find(Notification.class).single();
        assertThat(test(notification).getText()).contains("no locations");
    }

    @Test
    void beforeEnter_viaPlayerRoute_sessionCannotStart_forwardsToPlayerLibraryInstead() {
        BeforeEnterEvent event = eventFor("player/library/adv-1/run");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenThrow(new IllegalStateException("no locations"));

        view.beforeEnter(event);

        verify(event).forwardTo(PlayerLibraryView.class);
    }

    @Test
    void beforeEnter_viaPlayerRoute_adventureNotFound_forwardsToPlayerLibraryNotAuthorMenu() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location("player/library/missing/run"));
        when(event.getRouteParameters()).thenReturn(new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "missing")));
        when(accessService.findAdventureById(eq("missing"), any(UserData.class))).thenReturn(Optional.empty());

        view.beforeEnter(event);

        verify(event).forwardTo(PlayerLibraryView.class);
    }

    @Test
    void beforeEnter_viaTestRoute_adventureTheUserMayOnlyPlay_isRefused() {
        BeforeEnterEvent event = eventFor("author/adventures/adv-1/test");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.empty());

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
        verify(sessionFactory, never()).start(any(), any());
    }

    @Test
    void beforeEnter_viaPlayerRoute_adventureTheUserMayOnlyPlay_starts() {
        stubOpeningRoom("A grand throne room.");
        when(sessionFactory.start(eq("adv-1"), any(RunOwner.class))).thenReturn(session);
        BeforeEnterEvent event = eventFor("player/library/adv-1/run");
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.empty());

        view.beforeEnter(event);

        assertThat(test(find(MessageList.class, view).single()).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.");
    }

    @Test
    void beforeEnter_viaPlayerRoute_rendersTheOpeningRoomDescription() {
        stubOpeningRoom("A grand throne room.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);

        view.beforeEnter(eventFor("player/library/adv-1/run"));

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.");
    }

    // The author-only "Run Adventure" (AdventuresMenuView) and "Test" (AdventureEditorView)
    // buttons both land on the same author/adventures/:id/test path - AdventureRunView.menuRunPath
    // adds ?from=menu to tell them apart, since the class-based navigate(AdventureRunView.class,
    // RouteParameters) that would normally distinguish two @Route/@RouteAlias registrations can't:
    // both routes share an identically-shaped :adventureId parameter, so Vaadin always resolves
    // outbound navigation to the primary @Route regardless of which button was actually clicked.
    @Test
    void beforeEnter_viaMenuRoute_sessionCannotStart_forwardsToAdventuresMenuNotEditor() {
        BeforeEnterEvent event = eventFor(AdventureRunView.menuRunPath("adv-1"));
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenThrow(new IllegalStateException("no locations"));

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
    }

    @Test
    void beforeEnter_viaMenuRoute_adventureNotFound_forwardsToAdventuresMenu() {
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location(AdventureRunView.menuRunPath("missing")));
        when(event.getRouteParameters()).thenReturn(new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "missing")));
        when(accessService.findEditableAdventureById(eq("missing"), any(UserData.class))).thenReturn(Optional.empty());

        view.beforeEnter(event);

        verify(event).forwardTo(AdventuresMenuView.class);
    }

    @Test
    void beforeEnter_viaMenuRoute_rendersTheOpeningRoomDescription() {
        stubOpeningRoom("A grand throne room.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);

        view.beforeEnter(eventFor(AdventureRunView.menuRunPath("adv-1")));

        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.");
    }

    @Test
    void beforeEnter_withAPictureOnTheStartLocation_showsIt() {
        stubOpeningRoom("A grand throne room.", "pic-1");

        enterViaAuthorRoute();

        com.vaadin.flow.component.html.Image image = find(com.vaadin.flow.component.html.Image.class, view).single();
        assertThat(image.getParent().orElseThrow().isVisible()).isTrue();
    }

    @Test
    void beforeEnter_withNoPictureOnTheStartLocation_hidesTheImageRegion() {
        stubOpeningRoom("A grand throne room.", null);

        enterViaAuthorRoute();

        assertThat(find(com.vaadin.flow.component.html.Image.class, view).exists()).isFalse();
    }

    @Test
    void aPictureAction_persistsThroughAnUnrelatedSubsequentCommand() {
        stubOpeningRoom("A grand throne room.", null);
        enterViaAuthorRoute();
        when(session.submit("look at chest")).thenReturn(new RunResult(List.of("A dusty chest."), false));
        when(gameContext.getCurrentPictureId()).thenReturn("pic-1");

        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("look at chest");

        com.vaadin.flow.component.html.Image image = find(com.vaadin.flow.component.html.Image.class, view).single();
        assertThat(image.getParent().orElseThrow().isVisible()).isTrue();

        // An unrelated command follows - the mocked GameContext keeps returning "pic-1" since
        // nothing in this test resets it, exactly mirroring how the real GameContext leaves
        // currentPictureId untouched by a command that isn't a move, a look, or a PICTURE action.
        when(session.submit("take sword")).thenReturn(new RunResult(List.of("Taken."), false));
        test(messageInput).send("take sword");

        assertThat(image.getParent().orElseThrow().isVisible()).isTrue();
    }

    @Test
    void aFailedMove_leavesThePreviouslyShownPictureUnchanged() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        enterViaAuthorRoute();
        when(session.submit("go north")).thenReturn(new RunResult(List.of("You can't go that way."), false));
        // GameContext mock keeps returning "pic-1" since nothing changed it - a failed move never
        // reaches the code path that would call setCurrentPictureId.

        MessageInput messageInput = find(MessageInput.class, view).single();
        test(messageInput).send("go north");

        com.vaadin.flow.component.html.Image image = find(com.vaadin.flow.component.html.Image.class, view).single();
        assertThat(image.getParent().orElseThrow().isVisible()).isTrue();
    }

    @Test
    void aPictureThatNoLongerExistsInTheAdventure_doesNotCrash_andHidesTheImageRegion() {
        stubOpeningRoom("A grand throne room.", "missing-picture-id");

        enterViaAuthorRoute();

        assertThat(find(com.vaadin.flow.component.html.Image.class, view).exists()).isFalse();
    }

    @Test
    void theAdventuresFont_isAppliedToTheGameTextAndTheInput() {
        stubOpeningRoom("A grand throne room.");
        adventureData.setFont(com.pdg.adventure.model.AdventureFont.CINZEL);

        enterViaAuthorRoute();

        String expected = com.pdg.adventure.model.AdventureFont.CINZEL.cssFontFamily().orElseThrow();
        assertThat(find(MessageList.class, view).single().getStyle().get("--lumo-font-family")).isEqualTo(expected);
        assertThat(find(MessageInput.class, view).single().getStyle().get("--lumo-font-family")).isEqualTo(expected);
    }

    @Test
    void theDefaultFont_leavesTheApplicationFontAlone() {
        stubOpeningRoom("A grand throne room.");

        enterViaAuthorRoute();

        assertThat(find(MessageList.class, view).single().getStyle().get("--lumo-font-family")).isNull();
        assertThat(find(MessageInput.class, view).single().getStyle().get("--lumo-font-family")).isNull();
    }

    // A message with its own font arrives inside the turn's text, wrapped by FontMarkup (see MessageAction):
    // the turn stays one message, with the font's CSS class on that part of it.
    @Test
    void aMessageWithItsOwnFont_isShownInItWithinTheTurnsOneMessage() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        String nl = System.lineSeparator();
        String turn = "You read the note:" + nl
                      + FontMarkup.wrap("Meet me at midnight.", com.pdg.adventure.model.AdventureFont.SPECIAL_ELITE)
                      + nl + "You put it down.";
        when(session.submit("read note")).thenReturn(new RunResult(List.of(turn), false));

        test(find(MessageInput.class, view).single()).send("read note");

        assertThat(messages()).extracting(AdventureRunViewTest::shownText).containsExactly(
                "A grand throne room.", "read note", "You read the note:\nMeet me at midnight.\nYou put it down.");
        assertThat(textIn("run-font-special-elite")).containsExactly("Meet me at midnight.");
    }

    @Test
    void neitherTheGamesNorThePlayersText_canActAsHtml() {
        stubOpeningRoom("<b>A</b> cave.");
        enterViaAuthorRoute();
        when(session.submit("<i>go</i>")).thenReturn(new RunResult(List.of("- *no*"), false));

        test(find(MessageInput.class, view).single()).send("<i>go</i>");

        assertThat(messages()).extracting(AdventureRunViewTest::shownText)
                              .containsExactly("<b>A</b> cave.", "<i>go</i>", "- *no*");
    }

    @Test
    void messagesInARowWithTheSameFontShareOneNarratorLine() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        var font = com.pdg.adventure.model.AdventureFont.CAVEAT;
        when(session.submit("notes")).thenReturn(new RunResult(
                List.of(FontMarkup.wrap("My notebook:", font), FontMarkup.wrap("- Colonel Flint", font),
                        FontMarkup.wrap("- Doctor Moss", font)), false));

        test(find(MessageInput.class, view).single()).send("notes");

        List<MessageListItem> items = test(find(MessageList.class, view).single()).getMessages();
        assertThat(items).extracting(AdventureRunViewTest::shownText)
                         .containsExactly("A grand throne room.", "notes",
                                          "My notebook:\n- Colonel Flint\n- Doctor Moss");
        assertThat(textIn("run-font-caveat")).containsExactly("My notebook:\n- Colonel Flint\n- Doctor Moss");
    }

    @Test
    void theOpeningRoomIsSplitByFontToo() {
        stubOpeningRoom(com.pdg.adventure.server.engine.FontMarkup.wrap(
                "A faded poster.", com.pdg.adventure.model.AdventureFont.CINZEL));

        enterViaAuthorRoute();

        List<MessageListItem> items = test(find(MessageList.class, view).single()).getMessages();
        assertThat(items).extracting(AdventureRunViewTest::shownText).containsExactly("A faded poster.");
        assertThat(textIn("run-font-cinzel")).containsExactly("A faded poster.");
    }

    @Test
    void textWithoutAnyFontMarkerIsShownExactlyAsBefore_withNoFontClass() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submit("look")).thenReturn(new RunResult(List.of("line one", "line two"), false));

        test(find(MessageInput.class, view).single()).send("look");

        List<MessageListItem> items = test(find(MessageList.class, view).single()).getMessages();
        assertThat(shownText(items.getLast())).isEqualTo("line one\nline two");
        assertThat(items).noneMatch(item -> java.util.Arrays.stream(com.pdg.adventure.model.AdventureFont.values())
                .anyMatch(font -> font.cssClassName().map(item.getText()::contains).orElse(false)));
    }

    @Test
    void anOverlayOnThePicture_isShownOverItsCell_withoutCatchingClicks() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        com.pdg.adventure.model.PictureData open = new com.pdg.adventure.model.PictureData();
        open.setId("pic-2");
        open.setContentType("image/png");
        open.setPictureContent(TestSupporter.pictureContent("content-" + open.getId(), new byte[] {4, 5, 6}));
        adventureData.getPictureData().put("pic-2", open);
        when(gameContext.getOverlays())
                .thenReturn(List.of(new com.pdg.adventure.model.PictureOverlayData(3, 4, 2, 5, "pic-2")));

        enterViaAuthorRoute();

        List<com.vaadin.flow.component.html.Image> images = find(com.vaadin.flow.component.html.Image.class, view).all();
        assertThat(images).hasSize(2);
        com.vaadin.flow.component.html.Image overlay = images.get(1);
        assertThat(overlay.getStyle().get("left")).isEqualTo(3 * CELL_PERCENT + "%");
        assertThat(overlay.getStyle().get("top")).isEqualTo(4 * CELL_PERCENT + "%");
        assertThat(overlay.getStyle().get("width")).isEqualTo(2 * CELL_PERCENT + "%");
        assertThat(overlay.getStyle().get("height")).isEqualTo(5 * CELL_PERCENT + "%");
        assertThat(overlay.getParent().orElseThrow().getStyle().get("pointer-events")).isEqualTo("none");
    }

    @Test
    void anOverlayAddedByAClick_isShownThoughThePictureStaysTheSame() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        com.pdg.adventure.model.PictureData open = new com.pdg.adventure.model.PictureData();
        open.setId("pic-2");
        open.setContentType("image/png");
        open.setPictureContent(TestSupporter.pictureContent("content-" + open.getId(), new byte[] {4, 5, 6}));
        adventureData.getPictureData().put("pic-2", open);
        enterViaAuthorRoute();
        assertThat(find(com.vaadin.flow.component.html.Image.class, view).all()).hasSize(1);
        when(gameContext.getOverlays())
                .thenReturn(List.of(new com.pdg.adventure.model.PictureOverlayData(5, 5, 1, 1, "pic-2")));
        when(session.submitClick(MIDDLE, MIDDLE)).thenReturn(new RunResult(List.of("The door opens."), false, "What now?"));

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        assertThat(find(com.vaadin.flow.component.html.Image.class, view).all()).hasSize(2);
    }

    @Test
    void anOverlayWhosePictureIsGone_isSkipped() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        when(gameContext.getOverlays())
                .thenReturn(List.of(new com.pdg.adventure.model.PictureOverlayData(3, 4, 1, 1, "missing")));

        enterViaAuthorRoute();

        assertThat(find(com.vaadin.flow.component.html.Image.class, view).all()).hasSize(1);
    }

    @Test
    void pictureClick_insideThePicture_submitsTheCellToTheSession_andRendersTheResult() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submitClick(MIDDLE, MIDDLE)).thenReturn(new RunResult(List.of("The door opens."), false, "What now?"));

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        verify(session).submitClick(MIDDLE, MIDDLE);
        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.", "The door opens.\nWhat now?");
    }

    @Test
    void pictureClick_inTheMarginBesideThePicture_doesNotCallTheSession() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();

        // a square picture in a box twice as wide: x = 100 is empty margin
        view.handlePictureClick(100, 250, 1000, 500, 500, 500);

        verify(session, never()).submitClick(anyInt(), anyInt());
    }

    @Test
    void pictureClick_withoutASession_doesNothing() {
        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        verify(session, never()).submitClick(anyInt(), anyInt());
    }

    @Test
    void pictureClick_whenTheResultIsGameOver_disablesTheInputAndReleasesTheRun() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submitClick(MIDDLE, MIDDLE)).thenReturn(new RunResult(List.of(SystemMessageKey.SM14.defaultText()), true));

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        assertThat(find(MessageInput.class, view).single().isEnabled()).isFalse();
        verify(sessionFactory).release(any(RunOwner.class));
    }

    @Test
    void pictureClick_afterTheGameIsOver_isIgnored() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(session.submitClick(MIDDLE, MIDDLE)).thenReturn(new RunResult(List.of(SystemMessageKey.SM14.defaultText()), true));

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);
        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        verify(session, times(1)).submitClick(MIDDLE, MIDDLE);
    }

    @Test
    void pictureClick_whileTheGameAcceptsNoClicks_isIgnored_andTheCountdownCarriesOn() {
        enterWithATimeout();
        int token = lastToken();
        when(session.acceptsClicks()).thenReturn(false);
        int messagesBefore = test(find(MessageList.class, view).single()).getMessages().size();

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        verify(session, never()).submitClick(anyInt(), anyInt());
        assertThat(lastToken()).isEqualTo(token);
        assertThat(test(find(MessageList.class, view).single()).getMessages()).hasSize(messagesBefore);
    }

    @Test
    void thePointerOverThePicture_isAHandOnlyWhileClicksAreAccepted() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        when(session.acceptsClicks()).thenReturn(false);
        enterViaAuthorRoute();
        Image picture = find(Image.class, view).single();
        assertThat(picture.getStyle().get("cursor")).isNull();

        // the picture stays the same, only the click mode changes
        when(session.acceptsClicks()).thenReturn(true);
        when(session.submit("wait")).thenReturn(new RunResult(List.of("You wait."), false));
        test(find(MessageInput.class, view).single()).send("wait");
        assertThat(picture.getStyle().get("cursor")).isEqualTo("pointer");

        when(session.submit("quit")).thenReturn(new RunResult(List.of("Bye."), true));
        when(session.isGameOver()).thenReturn(true);
        test(find(MessageInput.class, view).single()).send("quit");
        assertThat(picture.getStyle().get("cursor")).isNull();
    }

    @Test
    void pictureClick_whileTheInputIsDisabled_isIgnored() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        find(MessageInput.class, view).single().setEnabled(false);

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        verify(session, never()).submitClick(anyInt(), anyInt());
    }

    /** Fires the DOM click event with the six values the browser reports, as the real picture would. */
    private static final class PictureTester extends ComponentTester<Image> {
        PictureTester(Image anImage) {
            super(anImage);
        }

        void click(double offsetX, double offsetY, double boxWidth, double boxHeight,
                   double naturalWidth, double naturalHeight) {
            ObjectNode data = JsonMapper.builder().build().createObjectNode();
            data.put("event.offsetX", offsetX);
            data.put("event.offsetY", offsetY);
            data.put("element.clientWidth", boxWidth);
            data.put("element.clientHeight", boxHeight);
            data.put("element.naturalWidth", naturalWidth);
            data.put("element.naturalHeight", naturalHeight);
            fireDomEvent("click", data);
        }
    }

    @Test
    void pictureClick_asTheBrowserReportsIt_reachesTheSessionAsTheCell() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        enterViaAuthorRoute();
        when(session.submitClick(COLUMN_AT_50, ROW_AT_75)).thenReturn(new RunResult(List.of("The door opens."), false, "What now?"));

        // 200 x 100 box showing a 400 x 200 picture, clicked at (50, 75): a quarter across, three quarters down
        new PictureTester(find(Image.class, view).single()).click(50, 75, 200, 100, 400, 200);

        verify(session).submitClick(COLUMN_AT_50, ROW_AT_75);
    }

    // --- Sounds: what PLAY actions queued is handed to the browser after each turn ---

    private final List<List<java.io.Serializable>> soundCalls = new java.util.ArrayList<>();
    private final List<String> soundScripts = new java.util.ArrayList<>();

    // --- Timeouts: the timer on the input is armed after each turn and answers with the token it was armed with ---

    // Each call: seconds (0 = disarmed), only while nothing typed, token
    private final List<List<java.io.Serializable>> timerCalls = new java.util.ArrayList<>();

    private int lastToken() {
        return (Integer) timerCalls.getLast().get(2);
    }

    private void assertArmed() {
        assertThat(timerCalls.getLast()).startsWith(5, true);
    }

    private void assertDisarmed() {
        assertThat(timerCalls.getLast()).startsWith(0, false);
    }

    private void enterWithATimeout() {
        stubOpeningRoom("A grand throne room.");
        when(session.inputTimeout()).thenReturn(Optional.of(new InputTimeout(5, true)));
        view.setInputTimerBrowser((script, params) -> timerCalls.add(List.of(params)));
        enterViaAuthorRoute();
    }

    private void timeoutAnswers(String aLine) {
        when(session.submitTimeout()).thenReturn(new RunResult(List.of(aLine), false, "What now?"));
    }

    private static final class TimerTester extends ComponentTester<MessageInput> {
        TimerTester(MessageInput anInput) {
            super(anInput);
        }

        void timeUp(int aToken) {
            ObjectNode data = JsonMapper.builder().build().createObjectNode();
            data.put("event.detail", aToken);
            fireDomEvent("ab-timeout", data);
        }
    }

    @Test
    void theOpeningRoom_armsTheTimer() {
        enterWithATimeout();

        assertArmed();
        assertThat(lastToken()).isPositive();
    }

    @Test
    void aTimeoutWithTheCurrentToken_isPlayed_andRearms() {
        enterWithATimeout();
        int token = lastToken();
        timeoutAnswers("Time passes...");

        view.handleTimeout(token);

        verify(session).submitTimeout();
        MessageList messageList = find(MessageList.class, view).single();
        assertThat(test(messageList).getMessages()).extracting(AdventureRunViewTest::shownText)
                .containsExactly("A grand throne room.", "Time passes...\nWhat now?");
        assertArmed();
        assertThat(lastToken()).isGreaterThan(token);
    }

    @Test
    void aTimeoutArmedBeforeATypedTurn_isIgnored() {
        enterWithATimeout();
        int token = lastToken();
        when(session.submit("wait")).thenReturn(new RunResult(List.of("You wait."), false));
        test(find(MessageInput.class, view).single()).send("wait");

        view.handleTimeout(token);

        verify(session, never()).submitTimeout();
    }

    @Test
    void aTimeoutFromBeforeAClick_isIgnored() {
        enterWithATimeout();
        int token = lastToken();
        when(session.submitClick(MIDDLE, MIDDLE)).thenReturn(new RunResult(List.of("You click."), false));
        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        view.handleTimeout(token);

        verify(session, never()).submitTimeout();
    }

    @Test
    void anAdventureWithoutATime_sendsNothingToTheInput() {
        stubOpeningRoom("A grand throne room.");
        view.setInputTimerBrowser((script, params) -> timerCalls.add(List.of(params)));
        enterViaAuthorRoute();
        when(session.submit("wait")).thenReturn(new RunResult(List.of("You wait."), false));

        test(find(MessageInput.class, view).single()).send("wait");

        assertThat(timerCalls).isEmpty();
    }

    @Test
    void aTimeoutWhileDisarmed_isIgnored() {
        enterWithATimeout();
        when(session.inputTimeout()).thenReturn(Optional.empty());
        when(session.submit("wait")).thenReturn(new RunResult(List.of("You wait."), false));
        test(find(MessageInput.class, view).single()).send("wait");
        assertDisarmed();

        view.handleTimeout(lastToken());

        verify(session, never()).submitTimeout();
    }

    @Test
    void aTimeout_isIgnored_whileTheInputIsDisabledOrWithoutASession() {
        view.handleTimeout(0);

        enterWithATimeout();
        find(MessageInput.class, view).single().setEnabled(false);
        view.handleTimeout(lastToken());

        verify(session, never()).submitTimeout();
    }

    @Test
    void gameOver_disarmsTheTimer() {
        enterWithATimeout();
        when(session.submit("quit")).thenReturn(new RunResult(List.of("Bye."), true));

        test(find(MessageInput.class, view).single()).send("quit");

        assertDisarmed();
    }

    @Test
    @ExpectedLogErrors(from = AdventureRunView.class, value = "Error during game play")
    void aTypedTurnThatThrows_rearmsTheTimer() {
        enterWithATimeout();
        int token = lastToken();
        when(session.submit("go")).thenThrow(new IllegalStateException("boom"));

        test(find(MessageInput.class, view).single()).send("go");

        assertArmed();
        assertThat(lastToken()).isGreaterThan(token);
    }

    @Test
    @ExpectedLogErrors(from = AdventureRunView.class, value = "Error during game play")
    void aClickThatThrows_rearmsTheTimer() {
        enterWithATimeout();
        int token = lastToken();
        when(session.submitClick(MIDDLE, MIDDLE)).thenThrow(new IllegalStateException("boom"));

        view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);

        assertArmed();
        assertThat(lastToken()).isGreaterThan(token);
    }

    @Test
    @ExpectedLogErrors(from = AdventureRunView.class, value = "Error during game play")
    void aFailureDuringPlay_isLogged_whetherTypedClickedOrTimedOut() {
        enterWithATimeout();
        when(session.submit("go")).thenThrow(new IllegalStateException("boom"));
        when(session.submitClick(MIDDLE, MIDDLE)).thenThrow(new IllegalStateException("boom"));
        when(session.submitTimeout()).thenThrow(new IllegalStateException("boom"));
        ListAppender<ILoggingEvent> log = captureLog();
        try {
            test(find(MessageInput.class, view).single()).send("go");
            assertLoggedOnce(log);

            log.list.clear();
            view.handlePictureClick(500, 250, 1000, 500, 2000, 1000);
            assertLoggedOnce(log);

            log.list.clear();
            view.handleTimeout(lastToken());
            assertLoggedOnce(log);
        } finally {
            releaseLog(log);
        }
    }

    @Test
    @ExpectedLogErrors(from = AdventureRunView.class, value = "Error during game play")
    void aTimeoutThatThrows_disarmsTheTimer_andShowsTheError() {
        enterWithATimeout();
        when(session.submitTimeout()).thenThrow(new IllegalStateException("boom"));

        view.handleTimeout(lastToken());

        assertDisarmed();
        assertThat(test(find(Notification.class).single()).getText()).isEqualTo("Error during game play: boom");
    }

    @Test
    void detachingTheView_makesAPendingTimeoutStale() {
        enterWithATimeout();
        int token = lastToken();

        UI.getCurrent().remove(view);
        view.handleTimeout(token);

        verify(session, never()).submitTimeout();
    }

    @Test
    void enteringAgain_makesThePreviousRunsTimeoutStale() {
        enterWithATimeout();
        int token = lastToken();

        enterViaAuthorRoute();
        view.handleTimeout(token);

        verify(session, never()).submitTimeout();
    }

    @Test
    void aConflictOnEnteringAgain_disarmsTheTimer() {
        enterWithATimeout();
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenThrow(new RunAlreadyActiveException());

        view.beforeEnter(eventFor("author/adventures/adv-1/test"));

        assertDisarmed();
    }

    @Test
    void aTimeoutEvent_asTheBrowserReportsIt_reachesTheSession() {
        enterWithATimeout();
        timeoutAnswers("Time passes...");

        new TimerTester(find(MessageInput.class, view).single()).timeUp(lastToken());

        verify(session).submitTimeout();
    }

    private void withRecordingSoundBrowser() {
        view.setSoundBrowser((script, params) -> {
            soundScripts.add(script);
            soundCalls.add(List.of(params));
        });
    }

    private void withASound(String anId) {
        com.pdg.adventure.model.SoundData sound = new com.pdg.adventure.model.SoundData();
        sound.setId(anId);
        sound.setName(anId);
        adventureData.getSoundData().put(anId, sound);
    }

    @Test
    void afterATurn_thePendingSoundInstructionsAreHandedToThePlayer() {
        withASound("snd-1");
        stubOpeningRoom("A cave.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        enterViaAuthorRoute();
        withRecordingSoundBrowser();
        when(session.submit("go north")).thenReturn(new RunResult(List.of("You head north."), false));
        when(gameContext.drainSoundInstructions())
                .thenReturn(List.of(new com.pdg.adventure.model.SoundInstruction("snd-1", 2)));

        test(find(MessageInput.class, view).single()).send("go north");

        assertThat(soundScripts).singleElement().satisfies(script -> assertThat(script).contains("abSound.play"));
        assertThat(soundCalls.getFirst()).hasSize(2);
        assertThat(soundCalls.getFirst().get(1)).isEqualTo(2);
    }

    @Test
    void aPendingSound_reachesThePageWithItsAudioElementAndCount() {
        withASound("snd-1");
        stubOpeningRoom("A cave.");
        enterViaAuthorRoute();
        ExecutedJavaScript sentByTheCommand = ExecutedJavaScript.capture();
        when(session.submit("go north")).thenReturn(new RunResult(List.of("You head north."), false));
        when(gameContext.drainSoundInstructions())
                .thenReturn(List.of(new com.pdg.adventure.model.SoundInstruction("snd-1", 2)));

        test(find(MessageInput.class, view).single()).send("go north");

        assertThat(sentByTheCommand.getExecutions())
                .filteredOn(execution -> execution.getExpression().contains("abSound.play"))
                .singleElement()
                .satisfies(execution -> {
                    assertThat(execution.getParameters()).hasSize(2);
                    assertThat(execution.getParameters().getFirst())
                            .isInstanceOf(com.vaadin.flow.dom.Element.class);
                    assertThat(execution.getParameters().getLast()).isEqualTo(2);
                });
    }

    @Test
    void aPlayInTheOpeningRoom_reachesThePage_onceTheViewIsAttached_afterTheScriptIsInstalled() {
        // The router calls beforeEnter before it attaches a new view, and beforeEnter renders the opening room.
        UI.getCurrent().remove(view);
        view = new AdventureRunView(sessionFactory, accessService);
        withASound("snd-1");
        stubOpeningRoom("A cave.");
        when(gameContext.drainSoundInstructions())
                .thenReturn(List.of(new com.pdg.adventure.model.SoundInstruction("snd-1", 1)));
        ExecutedJavaScript sent = ExecutedJavaScript.capture();

        enterViaAuthorRoute();
        UI.getCurrent().add(view);

        List<String> scripts = sent.getExecutions().stream().map(execution -> execution.getExpression()).toList();
        int install = indexOf(scripts, "if (!window.abSound)");
        int play = indexOf(scripts, "abSound.play");
        assertThat(install).as("script installed").isNotNegative();
        assertThat(play).as("opening room's play sent").isGreaterThan(install);
        assertThat(sent.getExecutions().get(play).getParameters())
                .first().isInstanceOf(com.vaadin.flow.dom.Element.class);
    }

    private static int indexOf(List<String> someScripts, String aPart) {
        for (int i = 0; i < someScripts.size(); i++) {
            if (someScripts.get(i).contains(aPart)) {
                return i;
            }
        }
        return -1;
    }

    @Test
    void aPlayForADeletedSound_isIgnored_andNothingIsAddedToTheTranscript() {
        stubOpeningRoom("A cave.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        enterViaAuthorRoute();
        withRecordingSoundBrowser();
        when(session.submit("go north")).thenReturn(new RunResult(List.of("You head north."), false));
        when(gameContext.drainSoundInstructions())
                .thenReturn(List.of(new com.pdg.adventure.model.SoundInstruction("gone", 1)));
        int linesBefore = test(find(MessageList.class, view).single()).getMessages().size();

        test(find(MessageInput.class, view).single()).send("go north");

        assertThat(soundScripts).isEmpty();
        assertThat(test(find(MessageList.class, view).single()).getMessages())
                .hasSize(linesBefore + 2); // the echoed input and "You head north." - nothing for the sound
    }

    @Test
    void gameOver_stopsAllSounds() {
        stubOpeningRoom("A cave.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        enterViaAuthorRoute();
        withRecordingSoundBrowser();
        when(session.submit("quit")).thenReturn(new RunResult(List.of("Bye."), true, ""));

        test(find(MessageInput.class, view).single()).send("quit");

        assertThat(soundScripts).anySatisfy(script -> assertThat(script).contains("abSound.stopAll()"));
    }

    @Test
    void aPlayInTheCommandThatEndsTheGame_isHeard_afterTheSoundsAlreadyPlayingAreStopped() {
        withASound("snd-1");
        stubOpeningRoom("A cave.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        enterViaAuthorRoute();
        withRecordingSoundBrowser();
        when(session.submit("win")).thenReturn(new RunResult(List.of("You win!"), true, ""));
        when(gameContext.drainSoundInstructions())
                .thenReturn(List.of(new com.pdg.adventure.model.SoundInstruction("snd-1", 1)));

        test(find(MessageInput.class, view).single()).send("win");

        int stopAll = indexOfScript("abSound.stopAll()");
        int play = indexOfScript("abSound.play");
        assertThat(stopAll).as("sounds already playing are stopped").isGreaterThanOrEqualTo(0);
        assertThat(play).as("the closing sound is played").isGreaterThanOrEqualTo(0);
        assertThat(stopAll).as("stopped first, so the closing sound is not cut off").isLessThan(play);
    }

    private int indexOfScript(String aFragment) {
        for (int i = 0; i < soundScripts.size(); i++) {
            if (soundScripts.get(i).contains(aFragment)) {
                return i;
            }
        }
        return -1;
    }

    @Test
    void enteringAgainInTheSameView_stopsAllSounds() {
        stubOpeningRoom("A cave.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        enterViaAuthorRoute();
        withRecordingSoundBrowser();

        enterViaAuthorRoute();

        assertThat(soundScripts).anySatisfy(script -> assertThat(script).contains("abSound.stopAll()"));
    }

    @Test
    void detaching_stopsAllSounds() {
        stubOpeningRoom("A cave.");
        when(sessionFactory.start(eq(adventureData.getId()), any(RunOwner.class))).thenReturn(session);
        enterViaAuthorRoute();
        withRecordingSoundBrowser();

        UI.getCurrent().remove(view);

        assertThat(soundScripts).anySatisfy(script -> assertThat(script).contains("abSound.stopAll()"));
    }

    @Test
    void attaching_armsTheFirstInteractionGate() {
        UI.getCurrent().remove(view);
        withRecordingSoundBrowser();
        soundScripts.clear();

        UI.getCurrent().add(view);

        assertThat(soundScripts).singleElement().satisfies(script -> assertThat(script).contains("keydown"));
    }

    // --- Ink and Paper ---

    private static final GameColour RED = new GameColour("#FF0000");
    private static final GameColour BLUE = new GameColour("#0000FF");

    /** Types "go"; the turn leaves the given ink in force and answers with the line and "What now?". */
    private List<MessageListItem> goAndLeaveInk(GameColour anInk, String aLine) {
        when(session.submit("go")).thenAnswer(_ -> {
            when(gameContext.getInk()).thenReturn(anInk);
            return new RunResult(List.of(aLine), false, "What now?");
        });
        test(find(MessageInput.class, view).single()).send("go");
        return messages();
    }

    private List<MessageListItem> messages() {
        return test(find(MessageList.class, view).single()).getMessages();
    }

    /** The text of a message as the browser shows it. */
    private static String shownText(MessageListItem anItem) {
        return org.jsoup.Jsoup.parseBodyFragment(anItem.getText()).body().wholeText();
    }

    /** All pieces of text, in any message, that carry this CSS class. */
    private List<String> textIn(String aClass) {
        return messages().stream()
                         .flatMap(item -> org.jsoup.Jsoup.parseBodyFragment(item.getText()).getElementsByClass(aClass)
                                                         .stream())
                         .map(org.jsoup.nodes.Element::wholeText).toList();
    }

    private List<String> redText() {
        return textIn("run-ink-ff0000");
    }

    private com.vaadin.flow.component.Component playSection() {
        return view.getChildren().filter(child -> child.getId().filter("play-section"::equals).isPresent())
                   .findFirst().orElseThrow();
    }

    private String paperOnShow() {
        return playSection().getElement().getStyle().get("background-color");
    }

    @Test
    void anInkInsideATurn_coloursTheRestOfItsMessage_andThePrompt() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();

        List<MessageListItem> items = goAndLeaveInk(RED, "You go.\n" + FontMarkup.inkMarker(RED) + "It burns!");

        assertThat(items).extracting(AdventureRunViewTest::shownText)
                         .containsExactly("A grand throne room.", "go", "You go.\nIt burns!\nWhat now?");
        assertThat(redText()).containsExactly("It burns!\nWhat now?");
        assertThat(view.getElement().getChildren().filter(child -> "style".equals(child.getTag()))
                       .map(com.vaadin.flow.dom.Element::getText))
                .singleElement().asString().contains("run-ink-ff0000");
    }

    @Test
    void theTurnAfterAnInk_startsInIt_andSoDoesThePlayersLine() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        when(gameContext.getInk()).thenReturn(RED);

        List<MessageListItem> items = goAndLeaveInk(null, "Hot." + FontMarkup.inkMarker(null) + "Cool.");

        assertThat(items).extracting(AdventureRunViewTest::shownText)
                         .containsExactly("A grand throne room.", "go", "Hot.Cool.\nWhat now?");
        assertThat(redText()).containsExactly("go", "Hot.");
    }

    @Test
    void aLostMarker_stillColoursThePrompt() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();

        List<MessageListItem> items = goAndLeaveInk(RED, "Your arm hurts.");

        assertThat(items).extracting(AdventureRunViewTest::shownText)
                         .containsExactly("A grand throne room.", "go", "Your arm hurts.\nWhat now?");
        assertThat(redText()).containsExactly("What now?");
    }

    @Test
    void anInkInTheOpeningRoom_coloursWhatFollowsIt() {
        stubOpeningRoom("A grand throne room.");
        when(session.prompt()).thenReturn("What now?");
        when(gameContext.runWorkflowOne()).thenAnswer(_ -> {
            when(gameContext.getInk()).thenReturn(RED);
            return new CommandExecutionResult(ExecutionResult.State.SUCCESS, FontMarkup.inkMarker(RED));
        });

        enterViaAuthorRoute();

        assertThat(messages()).extracting(AdventureRunViewTest::shownText).containsExactly("A grand throne room.\nWhat now?");
        assertThat(redText()).containsExactly("What now?");
    }

    @Test
    void aClick_andATimeout_startInTheInkInForce() {
        enterWithATimeout();
        when(gameContext.getInk()).thenReturn(RED);
        when(session.submitClick(anyInt(), anyInt())).thenReturn(new RunResult(List.of("Clicked."), false));
        timeoutAnswers("Time passes...");

        view.handleTimeout(lastToken());
        view.handlePictureClick(50, 75, 200, 100, 200, 100);

        assertThat(messages()).filteredOn(item -> !shownText(item).startsWith("A grand"))
                              .extracting(AdventureRunViewTest::shownText)
                              .containsExactly("Time passes...\nWhat now?", "Clicked.");
        assertThat(redText()).containsExactly("Time passes...\nWhat now?", "Clicked.");
    }

    @Test
    void thePaper_isBehindPictureAndText() {
        stubOpeningRoom("A grand throne room.", "pic-1");
        when(gameContext.getPaper()).thenReturn(BLUE);

        enterViaAuthorRoute();

        assertThat(paperOnShow()).isEqualTo("#0000FF");
        assertThat(playSection().getChildren().anyMatch(PictureDisplay.class::isInstance)).isTrue();
        assertThat(find(MessageList.class, view).single().getStyle().get("--lumo-body-text-color"))
                .isEqualTo("#FFFFFF");
    }

    @Test
    void aPaperSetDuringATurn_isShownWithoutAPictureToo() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();
        assertThat(paperOnShow()).isNull();
        when(gameContext.getPaper()).thenReturn(BLUE);

        goAndLeaveInk(null, "The sky falls.");

        assertThat(paperOnShow()).isEqualTo("#0000FF");
    }

    @Test
    void aNewGameInTheSameView_startsWithoutPaper() {
        stubOpeningRoom("A grand throne room.");
        when(gameContext.getPaper()).thenReturn(BLUE);
        enterViaAuthorRoute();
        assertThat(paperOnShow()).isEqualTo("#0000FF");
        when(sessionFactory.start(eq("adv-1"), any())).thenThrow(new RunAlreadyActiveException());

        view.beforeEnter(eventFor("author/adventures/adv-1/test"));

        assertThat(paperOnShow()).isNull();
    }

    @Test
    void withoutColours_nothingChanges() {
        stubOpeningRoom("A grand throne room.");
        enterViaAuthorRoute();

        List<MessageListItem> items = goAndLeaveInk(null, "You go.");

        assertThat(items).extracting(AdventureRunViewTest::shownText)
                         .containsExactly("A grand throne room.", "go", "You go.\nWhat now?");
        assertThat(paperOnShow()).isNull();
        assertThat(view.getElement().getChildren().filter(child -> "style".equals(child.getTag()))
                       .map(com.vaadin.flow.dom.Element::getText)).allMatch(String::isEmpty);
    }
}
