package com.pdg.adventure.server.engine;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.SystemMessageData;
import com.pdg.adventure.server.parser.Parser;
import com.pdg.adventure.server.storage.service.AdventureService;

/**
 * Bootstraps a browser-playable game session for a single, already-saved adventure.
 * Serves both the author's "Test" flow and a player's "Run Adventure" flow; access control
 * (who may load which adventure) is handled by the caller via AdventureAccessService, not here.
 * <p>
 * Every start reads the latest saved version of the adventure and has {@link RunLoader} build a fresh
 * {@link RunContext} for it, so runs never share engine state. Within one browser session only one run is active
 * at a time ({@link ActiveRun}, the one session-scoped bean): a second {@link #start} is refused with
 * {@link RunAlreadyActiveException} before anything is read, and {@link #startReplacingActive} is the explicit
 * takeover.
 * <p>
 * The returned session has not shown the opening room yet - the caller renders it, running the rendering
 * through {@link AdventureRunSession#runBound} so the adventure's system-message overrides apply.
 */
@Service
public class AdventureRunSessionFactory {

    private final AdventureService adventureService;
    private final RunLoader runLoader;
    private final ActiveRun activeRun;

    public AdventureRunSessionFactory(AdventureService anAdventureService, RunLoader aRunLoader,
                                      ActiveRun anActiveRun) {
        adventureService = anAdventureService;
        runLoader = aRunLoader;
        activeRun = anActiveRun;
    }

    /**
     * Starts a run of the adventure's latest saved version for the given owner.
     *
     * @throws RunAlreadyActiveException     if this browser session already has an active run; nothing has been
     *                                       changed in that case
     * @throws AdventureNotRunnableException if the adventure is unknown or has no location
     */
    public AdventureRunSession start(String anAdventureId, RunOwner anOwner) {
        if (activeRun.isActive()) {
            throw new RunAlreadyActiveException();
        }
        return startRun(anAdventureId, anOwner);
    }

    /** The explicit takeover: ends the active run (its next input reports "ended in another tab") and starts anew. */
    public AdventureRunSession startReplacingActive(String anAdventureId, RunOwner anOwner) {
        activeRun.supersedeActive();
        return startRun(anAdventureId, anOwner);
    }

    /**
     * Releases the run if {@code anOwner} still owns it, so the browser session may start another. A no-op for an
     * owner that no longer owns the run. The run's own state goes with its session; nothing else is cleared.
     */
    public void release(RunOwner anOwner) {
        activeRun.release(anOwner);
    }

    private AdventureRunSession startRun(String anAdventureId, RunOwner anOwner) {
        AdventureData adventureData = adventureService.findAdventureById(anAdventureId)
                                                      .orElseThrow(() -> new AdventureNotRunnableException(anAdventureId));
        GameContext.RunIdentity identity = new GameContext.RunIdentity(anOwner.getPlayerId(), adventureData.getId(),
                                                                       adventureData.getTitle(),
                                                                       adventureData.getBuilderVersion());
        RunContext run = runLoader.load(adventureData, identity, systemMessageOverrides(adventureData));
        GameLoop gameLoop = new GameLoop(new Parser(run.vocabulary()), run.game(), run.variables());
        AdventureRunSession session = new AdventureRunSession(gameLoop, run);
        activeRun.register(session, anOwner);
        return session;
    }

    private static Map<String, String> systemMessageOverrides(AdventureData anAdventureData) {
        Map<String, String> overrides = new HashMap<>();
        for (SystemMessageData override : anAdventureData.getSystemMessages().values()) {
            overrides.put(override.getKey(), override.getText());
        }
        return overrides;
    }
}
