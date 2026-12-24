package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.ScrollIntoViewOption;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.router.*;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.VaadinSessionState;
import jakarta.annotation.security.RolesAllowed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.server.action.MovePlayerAction;
import com.pdg.adventure.server.engine.*;
import com.pdg.adventure.server.engine.AdventureRunSession.RunResult;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.view.player.PlayerLibraryView;
import com.pdg.adventure.view.sound.SoundPlayButton;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.FlashNotifier;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewHints;


/**
 * Interactive play, reached three ways: an author "testing" their own adventure from
 * AdventureEditorView, an author/admin running one from AdventuresMenuView, or a player running
 * one they're assigned to from PlayerLibraryView. Same session, same UI in all three cases —
 * only the route and the Back destination differ.
 * <p>
 * Callers MUST navigate here via the static *Path(...) methods below (a path string, not
 * {@code navigate(AdventureRunView.class, ...)}). Two route templates are registered for this
 * class with an identically-shaped :adventureId parameter, so Vaadin's outbound URL generation
 * for class-based navigation can't tell them apart and always resolves to the primary @Route —
 * silently sending players to an author-only URL. Navigating by literal path string sidesteps
 * that: incoming route matching (unlike outbound URL generation) does correctly consider
 * aliases. The two author-side origins share one path, so they're disambiguated with a
 * "from=menu" query parameter instead.
 */
@Route(value = "author/adventures/:adventureId/test", layout = AdventuresMainLayout.class)
@RouteAlias(value = "player/library/:adventureId/run", layout = AdventuresMainLayout.class)
@RolesAllowed({"ROLE_AUTHOR", "ROLE_PLAYER"})
public class AdventureRunView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

    private static final Logger LOG = LoggerFactory.getLogger(AdventureRunView.class);
    private static final String PLAYER_ROUTE_PREFIX = "player/";
    private static final String FROM_QUERY_PARAM = "from";
    private static final String FROM_MENU = "menu";
    private static final String LUMO_FONT_FAMILY = "--lumo-font-family";
    private static final String EVENT_DETAIL = "event.detail";

    private enum Origin { EDITOR, MENU, LIBRARY }

    private final transient AdventureRunSessionFactory sessionFactory;
    private final transient AdventureAccessService accessService;
    private final MessageList messageList = new MessageList();
    private final MessageInput messageInput = new MessageInput();
    private final PictureDisplay pictureDisplay = new PictureDisplay(this::onCellClicked);
    private final RunColours runColours;
    private final RunTakeover runTakeover = new RunTakeover(this::takeOverRun, this::navigateBack);

    private final RunOwner runOwner = new RunOwner(ViewHints.getCurrentUser().getId());

    private transient AdventureRunSession session;
    private transient AdventureData adventureData;
    // The hidden audio elements that serve the adventure's sounds to the browser, created when a sound is first played.
    private final transient Map<String, Element> soundElements = new HashMap<>();
    private transient UI attachedUi;
    private transient SoundPlayer soundPlayer = new SoundPlayer(this::runInBrowser, this::soundElement);
    // The router calls beforeEnter, which renders the opening room, before it attaches a new view: its sound scripts
    // wait here until onAttach has installed the page script.
    private final List<BrowserScript> scriptsUntilAttached = new ArrayList<>();
    private transient InputTimer inputTimer = new InputTimer(
            (script, params) -> messageInput.getElement().executeJs(script, (Object[]) params));
    // Goes up whenever the timer is armed, disarmed or left behind, so that only the latest countdown counts.
    private int timeoutToken;
    private String adventureId;
    private String pageTitle = "Adventure";
    private Origin origin = Origin.EDITOR;

    public AdventureRunView(AdventureRunSessionFactory aSessionFactory, AdventureAccessService anAccessService) {
        sessionFactory = aSessionFactory;
        accessService = anAccessService;

        messageList.setSizeFull();
        messageInput.setWidthFull();
        messageInput.focus();
        messageInput.addSubmitListener(this::handleSubmit);
        // The third input stream beside typing and clicking: the player did nothing in time (see InputTimer).
        messageInput.getElement()
                    .addEventListener(InputTimer.EVENT,
                                      event -> handleTimeout(event.getEventData().get(EVENT_DETAIL).asInt()))
                    .addEventData(EVENT_DETAIL);
        // Fixed row: never let the flex algorithm shrink this to make room for playSection.
        messageInput.getStyle().set("flex-shrink", "0");

        Button backButton = new Button("Back", _ -> navigateBack());
        // Fixed row: never let the flex algorithm shrink this to make room for playSection.
        backButton.getStyle().set("flex-shrink", "0");

        // Its own scrollable region, independent of the page: as the conversation grows, this
        // scrolls internally instead of pushing the picture, Back button or MessageInput out of
        // view. Sized by playSection.expand() below - grows to fill whatever room the picture
        // (when shown) doesn't need, and shrinks to make room for it otherwise.
        VerticalLayout messageListContainer = new VerticalLayout(messageList);
        messageListContainer.setWidthFull();
        messageListContainer.setPadding(false);
        messageListContainer.getStyle().set("overflow-y", "auto");
        messageListContainer.getStyle().set("border", "1px solid #e0e0e0");
        messageListContainer.scrollIntoView(
                ScrollIntoViewOption.Behavior.SMOOTH, ScrollIntoViewOption.Block.END, ScrollIntoViewOption.Inline.START
        );

        // The combined picture+description section: the picture (when shown) takes only the
        // natural space it needs (capped at 1280x720 and at half the window height above), and the description always fills
        // whatever is left - the full section when there's no picture, a shrunk remainder when
        // there is.
        VerticalLayout playSection = new VerticalLayout(pictureDisplay, messageListContainer);
        playSection.setId("play-section");
        playSection.setWidthFull();
        playSection.setPadding(false);
        playSection.expand(messageListContainer);
        playSection.getStyle().set("border", "1px solid #e0e0e0");
        // A flex child's default min-height is "auto" (its content's natural size), not 0 - so
        // without this, playSection refuses to shrink below its content's height and can blow
        // out the root layout, pushing the Back button off screen (root's overflow:hidden plus
        // messageInput.focus() scrolling the page down to keep the input visible is what actually
        // hides it - see backButton/messageInput's flex-shrink:0 below for the other half of the
        // fix).
        playSection.getStyle().set("min-height", "0");

        // Back button, play section and input are direct siblings of the same fixed-height root,
        // with only the play section allowed to grow/shrink - so all three stay on screen
        // together and only messageListContainer ever scrolls internally.
        setSizeFull();
        setPadding(true);
        getStyle().set("overflow", "hidden");
        add(backButton, playSection, messageInput);
        expand(playSection);
        runColours = new RunColours(playSection, messageList);
        getElement().appendChild(runColours.styleElement());
    }

    /** AdventureEditorView's "Test" button should navigate here. */
    public static String editorTestPath(String anAdventureId) {
        return "author/adventures/%s/test".formatted(anAdventureId);
    }

    /** AdventuresMenuView's "Run Adventure" button should navigate here. */
    public static String menuRunPath(String anAdventureId) {
        return "author/adventures/%s/test?%s=%s".formatted(anAdventureId, FROM_QUERY_PARAM, FROM_MENU);
    }

    /** PlayerLibraryView's "Run Adventure" button (and double-click) should navigate here. */
    public static String libraryRunPath(String anAdventureId) {
        return "player/library/%s/run".formatted(anAdventureId);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        origin = resolveOrigin(event.getLocation());

        // Not using AdventureRouteResolver.resolveAdventureOrForward here: it always forwards to
        // the author-only AdventuresMenuView, which a pure PLAYER can't access. Resolve without
        // forwarding, then send the user back to wherever they actually came from.
        // The author's test run is part of the editor and needs write access; playing from the library does not.
        Optional<AdventureData> resolvedAdventure = origin == Origin.LIBRARY
                ? AdventureRouteResolver.resolveAdventure(event, accessService)
                : AdventureRouteResolver.resolveEditableAdventure(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            // No adventureId to route back to an editor-with-id URL, so EDITOR and MENU both
            // land on the author's adventure list here.
            if (origin == Origin.LIBRARY) {
                event.forwardTo(PlayerLibraryView.class);
            } else {
                event.forwardTo(AdventuresMenuView.class);
            }
            return;
        }
        adventureData = resolvedAdventure.get();
        adventureId = adventureData.getId();
        pageTitle = (origin == Origin.LIBRARY ? "Playing: " : "Test: ") + adventureData.getTitle();
        applyFont(adventureData.getFont());

        if (session != null) {
            // The router reuses this view instance when the same route is entered again (e.g. with another
            // adventure id). Its own earlier run must not count as "another game running".
            sessionFactory.release(runOwner);
            session = null;
            messageList.setItems(List.of());
            pictureDisplay.clear();
            runColours.showPaper(null);
            stopAndForgetSounds();
            disarmInputTimer();
        }
        try {
            session = sessionFactory.start(adventureData.getId(), runOwner);
        } catch (RunAlreadyActiveException _) {
            // Another game of this browser session is still active - possibly in a tab that was refreshed or
            // crashed. On a first entry the view is not attached yet, so RunTakeover waits for onAttach.
            messageInput.setEnabled(false);
            runTakeover.offer(isAttached());
            return;
        } catch (RuntimeException e) {
            FlashNotifier.flash("Could not start the adventure: " + e.getMessage());
            forwardToOrigin(event);
            return;
        }
        enableAndFocusInput();
        renderOpeningRoom();
    }

    private void renderOpeningRoom() {
        try {
            MovePlayerAction movePlayerAction = new MovePlayerAction(session.getGameContext().getCurrentLocation(),
                                                                     session.getGameContext(), session.run().variables());
            GameColour inkBefore = inkInForce();
            ExecutionResult result = session.runBound(movePlayerAction::execute);
            renderNarratorLines(List.of(result.getResultMessage()), session.prompt(), inkBefore);
            refreshPictureDisplay();
            refreshPaper();
            playPendingSounds();
        } catch (RuntimeException e) {
            reportGameplayError(e);
        }
        // A Workflow I entry of the opening room may already have set a time.
        armInputTimer();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        attachedUi = attachEvent.getUI();
        soundPlayer.installScript();
        scriptsUntilAttached.forEach(
                waiting -> runInBrowser(waiting.script(), waiting.parameters().toArray(Serializable[]::new)));
        scriptsUntilAttached.clear();
        runTakeover.viewAttached();
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        super.onDetach(detachEvent);
        soundPlayer.stopAll();
        // The script stops on its own once the input is gone; a timeout already on its way is dropped.
        timeoutToken++;
        attachedUi = null;
        scriptsUntilAttached.clear();
        runOwner.markGone();
        // On logout or session expiry Vaadin closes the session before it detaches its UIs. The session-scoped
        // ActiveRun cannot be resolved then, and it is destroyed with the session anyway.
        VaadinSession vaadinSession = VaadinSession.getCurrent();
        if (vaadinSession != null && vaadinSession.getState() == VaadinSessionState.OPEN) {
            sessionFactory.release(runOwner);
        }
    }

    // A disabled element cannot take focus, so the constructor's focus() is lost whenever the input starts out
    // disabled (after a conflict, or after a game over on a reused view): focus it again once it is enabled.
    private void enableAndFocusInput() {
        messageInput.setEnabled(true);
        messageInput.focus();
    }

    private void takeOverRun() {
        soundPlayer.stopAll();
        try {
            session = sessionFactory.startReplacingActive(adventureData.getId(), runOwner);
        } catch (RuntimeException e) {
            FlashNotifier.flash("Could not start the adventure: " + e.getMessage());
            navigateBack();
            return;
        }
        enableAndFocusInput();
        renderOpeningRoom();
    }

    /**
     * Sets Lumo's font-family property on the game text and the input only (not on the Back button or
     * the page), so the rest of the app keeps its font. DEFAULT removes the override.
     * <p>
     * TODO: Review needed — scope is the message list and input; the picture and the Back button keep the app font.
     */
    private void applyFont(AdventureFont aFont) {
        for (Component gameText : List.of(messageList, messageInput)) {
            aFont.cssFontFamily().ifPresentOrElse(
                    family -> gameText.getStyle().set(LUMO_FONT_FAMILY, family),
                    () -> gameText.getStyle().remove(LUMO_FONT_FAMILY));
        }
    }

    private static Origin resolveOrigin(Location location) {
        if (location.getPath().startsWith(PLAYER_ROUTE_PREFIX)) {
            return Origin.LIBRARY;
        }
        List<String> from = location.getQueryParameters().getParameters().getOrDefault(FROM_QUERY_PARAM, List.of());
        return from.contains(FROM_MENU) ? Origin.MENU : Origin.EDITOR;
    }

    private void handleSubmit(MessageInput.SubmitEvent event) {
        if (session == null) {
            return;
        }
        String input = event.getValue();
        MessageListItem playersLine = new MessageListItem(input);
        runColours.colour(playersLine, inkInForce());
        messageList.addItem(playersLine);
        try {
            handleInput(input);
        } catch (RuntimeException e) {
            reportGameplayError(e);
            // The browser stopped the countdown when the line was submitted.
            armInputTimer();
        }
    }

    private void handleInput(final String input) {
        play(() -> session.submit(input));
    }

    /**
     * A click on the picture: the offsets are measured from the top-left corner of the box that shows the picture, the
     * natural size is the picture's own. Clicks outside the drawn picture (the margin of a letterboxed one) are ignored,
     * and so are all clicks while the input is disabled: the game is over, or another game of this browser session runs.
     * While the game's ClickMode is OFF a click is ignored too, and a running countdown carries on.
     * TODO: Review needed — a click is not echoed into the message list the way typed input is.
     */
    void handlePictureClick(double anOffsetX, double anOffsetY, double aBoxWidth, double aBoxHeight,
                            double aNaturalWidth, double aNaturalHeight) {
        pictureDisplay.clickAt(anOffsetX, anOffsetY, aBoxWidth, aBoxHeight, aNaturalWidth, aNaturalHeight);
    }

    private void onCellClicked(int aColumn, int aRow) {
        if (session == null || !messageInput.isEnabled() || !session.acceptsClicks()) {
            return;
        }
        try {
            play(() -> session.submitClick(aColumn, aRow));
        } catch (RuntimeException e) {
            reportGameplayError(e);
            armInputTimer();
        }
    }

    /**
     * The countdown armed with this token ran out. Ignored when it is no longer the current one (a line, a click or
     * another run came first), when no countdown is armed, when there is no game, or while the input is disabled.
     */
    void handleTimeout(int aToken) {
        if (session == null || !messageInput.isEnabled() || !inputTimer.isArmed() || aToken != timeoutToken) {
            return;
        }
        try {
            play(session::submitTimeout);
        } catch (RuntimeException e) {
            // TODO: Review needed — after a timeout that failed the countdown stays off until the next input, so that a
            //  broken Workflow II entry does not report its error every few seconds.
            disarmInputTimer();
            reportGameplayError(e);
        }
    }

    /** What the player sees of a failure during play, and what the log keeps of it. */
    private static void reportGameplayError(RuntimeException anException) {
        LOG.error("Error during game play", anException);
        FlashNotifier.show(String.format(GAMEPLAY_ERROR_TXT, anException.getMessage()));
    }

    /** Starts the countdown the game asks for now; none if it just waits. */
    private void armInputTimer() {
        session.inputTimeout().ifPresentOrElse(timeout -> inputTimer.arm(timeout, ++timeoutToken),
                                               this::disarmInputTimer);
    }

    private void disarmInputTimer() {
        inputTimer.disarm(++timeoutToken);
    }

    /** For tests: replaces where the timer script runs. */
    void setInputTimerBrowser(InputTimer.Browser aBrowser) {
        inputTimer = new InputTimer(aBrowser);
    }

    /** Runs a turn and shows it; its text starts in the ink that was in force before it. */
    private void play(Supplier<RunResult> aTurn) {
        GameColour inkBefore = inkInForce();
        render(aTurn.get(), inkBefore);
    }

    private GameColour inkInForce() {
        return session.getGameContext().getInk();
    }

    private void render(RunResult result, GameColour anInkBefore) {
        renderNarratorLines(result.lines(), result.prompt(), anInkBefore);
        refreshPictureDisplay();
        refreshPaper();
        if (result.gameOver()) {
            // TODO: Review needed — the spec says everything stops when the game ends, but is silent on a PLAY in the
            //  command that ends it. What was playing is stopped first, so a closing sound (a fanfare) is heard; it
            //  ends when the player leaves the play screen.
            soundPlayer.stopAll();
        }
        playPendingSounds();
        messageInput.setEnabled(!result.gameOver());
        if (result.gameOver()) {
            disarmInputTimer();
            sessionFactory.release(runOwner);
        } else {
            armInputTimer();
        }
    }

    /** Hands what PLAY actions queued during the turn to the browser; a sound no longer in the adventure is skipped. */
    private void playPendingSounds() {
        soundPlayer.apply(session.getGameContext().drainSoundInstructions());
    }

    private void runInBrowser(String aScript, Serializable... someParameters) {
        if (attachedUi != null) {
            attachedUi.getPage().executeJs(aScript, (Object[]) someParameters);
        } else {
            scriptsUntilAttached.add(new BrowserScript(aScript, List.of(someParameters)));
        }
    }

    private record BrowserScript(String script, List<Serializable> parameters) implements Serializable {
    }

    /** The hidden audio element that serves the sound, or null when the adventure has no such sound (any more). */
    private Element soundElement(String aSoundId) {
        SoundData sound = adventureData == null ? null : adventureData.getSoundData().get(aSoundId);
        if (sound == null) {
            return null;
        }
        return soundElements.computeIfAbsent(aSoundId, _ -> {
            Element audio = new Element("audio");
            audio.setAttribute("preload", "none");
            audio.getStyle().set("display", "none");
            audio.setAttribute("src", SoundPlayButton.audioHandler(sound::audioBytes));
            getElement().appendChild(audio);
            return audio;
        });
    }

    private void stopAndForgetSounds() {
        soundPlayer.stopAll();
        soundElements.values().forEach(Element::removeFromParent);
        soundElements.clear();
    }

    /** For tests: replaces where the sound scripts run, keeping the view's own sound lookup. */
    void setSoundBrowser(SoundPlayer.Browser aBrowser) {
        soundPlayer = new SoundPlayer(aBrowser, this::soundElement);
    }

    /**
     * Shows what the game told, and the question that asks for the next input as its last line, if there is one.
     *
     * @param aStartInk the ink the lines start in; Ink actions among them have left markers
     */
    private void renderNarratorLines(List<String> lines, String prompt, GameColour aStartInk) {
        List<String> all = new ArrayList<>(lines);
        if (prompt != null && !prompt.isBlank()) {
            // The marker of an Ink is lost when a later action of its command fails; the question is in the new ink anyway.
            GameColour ink = inkInForce();
            boolean isInkLost = !Objects.equals(ink, FontMarkup.inkAfter(String.join("\n", lines), aStartInk));
            all.add(isInkLost ? FontMarkup.inkMarker(ink) + prompt : prompt);
        }
        // A message with its own font wraps its text in markers and an Ink leaves one (FontMarkup); each run of one
        // font and ink becomes a message of its own, tagged with their CSS classes. Text without markers is one
        // message, as always.
        // TODO: Review needed — one message bubble per run: a marked message between plain lines splits the
        //  turn into several bubbles instead of staying inside one.
        for (FontMarkup.Segment segment : FontMarkup.split(String.join("\n", all), aStartInk)) {
            MessageListItem item = new MessageListItem(segment.text());
            segment.font().cssClassName().ifPresent(item::addClassNames);
            runColours.colour(item, segment.ink());
            messageList.addItem(item);
        }
    }

    private void refreshPaper() {
        runColours.showPaper(session.getGameContext().getPaper());
    }

    private void refreshPictureDisplay() {
        GameContext context = session.getGameContext();
        pictureDisplay.show(context.getCurrentPictureId(), context.getOverlays(), adventureData.getPictureData());
        pictureDisplay.setClickable(session.acceptsClicks() && !session.isGameOver());
    }

    private void navigateBack() {
        switch (origin) {
            case LIBRARY -> HistoryNavigation.navigateUp(PlayerLibraryView.class);
            case MENU -> HistoryNavigation.navigateUp(AdventuresMenuView.class);
            case EDITOR -> HistoryNavigation.navigateUp(AdventureEditorView.class, routeParameters(adventureId));
        }
    }

    private void forwardToOrigin(BeforeEnterEvent event) {
        switch (origin) {
            case LIBRARY -> event.forwardTo(PlayerLibraryView.class);
            case MENU -> event.forwardTo(AdventuresMenuView.class);
            case EDITOR -> event.forwardTo(AdventureEditorView.class, routeParameters(adventureId));
        }
    }

    private static RouteParameters routeParameters(String anAdventureId) {
        return new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), anAdventureId));
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    private static final String GAMEPLAY_ERROR_TXT = "Error during game play: %s";
}
