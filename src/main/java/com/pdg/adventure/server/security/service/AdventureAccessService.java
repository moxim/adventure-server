package com.pdg.adventure.server.security.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureSummary;
import com.pdg.adventure.security.model.AdventureAuthor;
import com.pdg.adventure.security.model.AdventurePlayer;
import com.pdg.adventure.security.model.Role;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.repository.AdventureAuthorRepository;
import com.pdg.adventure.server.security.repository.AdventurePlayerRepository;
import com.pdg.adventure.server.storage.service.AdventureDuplicator;
import com.pdg.adventure.server.storage.service.AdventureExporter;
import com.pdg.adventure.server.storage.service.AdventureImporter;
import com.pdg.adventure.server.storage.service.AdventureService;

/**
 * Enforces adventure access rules:
 * - ADMIN  : full access to all adventures; can assign an AUTHOR to any orphaned adventure
 *            and assign/remove PLAYERs
 * - AUTHOR : CRUD on adventures they own; auto-assigned as author on creation
 * - PLAYER : read-only on adventures they have been assigned to
 *
 * Note: MongoDB (adventure data) and MySQL (assignments) cannot share a single ACID transaction.
 * Methods that write to both stores are annotated @Transactional to guard the MySQL side; the
 * MongoDB write is performed first so that the adventure ID is available for the assignment row.
 */
@Service
public class AdventureAccessService {

    private final AdventureService adventureService;
    private final AdventureDuplicator adventureDuplicator;
    private final AdventureExporter adventureExporter;
    private final AdventureImporter adventureImporter;
    private final AdventureAuthorRepository authorRepository;
    private final AdventurePlayerRepository playerRepository;

    public AdventureAccessService(AdventureService adventureService,
                                  AdventureDuplicator adventureDuplicator,
                                  AdventureExporter adventureExporter,
                                  AdventureImporter adventureImporter,
                                  AdventureAuthorRepository authorRepository,
                                  AdventurePlayerRepository playerRepository) {
        this.adventureService = adventureService;
        this.adventureDuplicator = adventureDuplicator;
        this.adventureExporter = adventureExporter;
        this.adventureImporter = adventureImporter;
        this.authorRepository = authorRepository;
        this.playerRepository = playerRepository;
    }

    // -------------------------------------------------------------------------
    // Access checks
    // -------------------------------------------------------------------------

    public boolean canRead(String adventureId, UserData user) {
        if (user.getRoles().contains(Role.ADMIN)) return true;
        if (isAssignedAuthor(adventureId, user)) return true;
        return playerRepository.existsByIdAdventureIdAndUser(adventureId, user);
    }

    public boolean canWrite(String adventureId, UserData user) {
        if (user.getRoles().contains(Role.ADMIN)) return true;
        return isAssignedAuthor(adventureId, user);
    }

    private boolean isAssignedAuthor(String adventureId, UserData user) {
        return authorRepository.findByAdventureId(adventureId)
                               .map(a -> a.getUser().getId().equals(user.getId()))
                               .orElse(false);
    }

    // -------------------------------------------------------------------------
    // Adventure lifecycle (writes to both MongoDB and MySQL)
    // -------------------------------------------------------------------------

    /**
     * Returns the adventure if the user can read it, empty otherwise.
     */
    public Optional<AdventureData> findAdventureById(String adventureId, UserData user) {
        if (!canRead(adventureId, user)) {
            return Optional.empty();
        }
        return adventureService.findAdventureById(adventureId);
    }

    /**
     * Returns the adventure if the user can write it, empty otherwise. The editor views load with this: a user who is
     * only assigned as a PLAYER must neither see how an adventure works nor change it.
     */
    public Optional<AdventureData> findEditableAdventureById(String adventureId, UserData user) {
        if (!canWrite(adventureId, user)) {
            return Optional.empty();
        }
        return adventureService.findAdventureById(adventureId);
    }

    /**
     * Saves changes to an existing adventure. Requires write access.
     */
    public void saveAdventureData(AdventureData adventure, UserData user) {
        if (!canWrite(adventure.getId(), user)) {
            throw new AccessDeniedException("No write access to adventure: " + adventure.getId());
        }
        adventureService.saveAdventureData(adventure);
    }

    /**
     * Saves the adventure to MongoDB and auto-assigns the given user as its AUTHOR in MySQL.
     * Call this instead of saveAdventureData when creating a new adventure.
     */
    @Transactional
    public AdventureData createAdventure(AdventureData adventure, UserData author) {
        adventureService.saveAdventureData(adventure);
        authorRepository.save(new AdventureAuthor(adventure.getId(), author));
        return adventure;
    }

    /**
     * Copies the adventure (all locations, items, pictures, vocabulary, ...) under new ids and makes
     * the given user the copy's AUTHOR. Requires write access to the source: ADMIN or AUTHOR ownership.
     * <p>
     * TODO: Review needed — requires write access (not just read), so an assigned PLAYER cannot copy an
     * adventure's content; alternative: allow anyone who can read it.
     * TODO: Review needed — assigned players are not copied; the copy starts with its author only.
     * TODO: Review needed — when an ADMIN duplicates, the admin (not the original author) owns the copy.
     *
     * @return the new adventure, titled "<original title> (copy)"
     */
    @Transactional
    public AdventureSummary duplicateAdventure(String adventureId, UserData user) {
        if (!canWrite(adventureId, user)) {
            throw new AccessDeniedException("No write access to adventure: " + adventureId);
        }
        AdventureSummary source = findSummary(adventureId).orElseThrow(
                () -> new IllegalArgumentException("Adventure not found: " + adventureId));

        String copyId = adventureDuplicator.duplicate(adventureId, source.title() + " (copy)");
        try {
            // flush so a failing INSERT surfaces here, not at commit time after this catch
            authorRepository.saveAndFlush(new AdventureAuthor(copyId, user));
        } catch (RuntimeException e) {
            // MongoDB and MySQL cannot share a transaction: don't leave an author-less copy behind
            adventureService.deleteAdventure(copyId);
            throw e;
        }
        return findSummary(copyId).orElseThrow(
                () -> new IllegalStateException("Duplicated adventure vanished: " + copyId));
    }

    private Optional<AdventureSummary> findSummary(String anAdventureId) {
        return adventureService.getAdventureSummaries(List.of(anAdventureId)).stream().findFirst();
    }

    /** An adventure read from a file, and whether the file came from another version of the builder. */
    public record ImportedAdventure(AdventureSummary adventure, boolean builderVersionDiffers) {
    }

    /**
     * The adventure as a JSON file (see {@link AdventureExporter}). Requires write access: ADMIN or AUTHOR ownership.
     * <p>
     * TODO: Review needed — requires write access (not just read), so an assigned PLAYER cannot export an
     * adventure's content; alternative: allow anyone who can read it.
     */
    public byte[] exportAdventure(String adventureId, UserData user) {
        if (!canWrite(adventureId, user)) {
            throw new AccessDeniedException("No write access to adventure: " + adventureId);
        }
        return adventureExporter.export(adventureId);
    }

    /**
     * Reads an adventure file into this database as a new adventure (see {@link AdventureImporter}) and makes the
     * given user its AUTHOR. Requires the AUTHOR or ADMIN role.
     * <p>
     * TODO: Review needed — the title is kept as is; alternative: add a suffix when the user already has an
     * adventure with that title.
     *
     * @throws com.pdg.adventure.server.exception.AdventureImportException if the file cannot be imported
     */
    @Transactional
    public ImportedAdventure importAdventure(byte[] json, UserData user) {
        if (!user.getRoles().contains(Role.AUTHOR) && !user.getRoles().contains(Role.ADMIN)) {
            throw new AccessDeniedException("Only authors can import adventures");
        }
        AdventureImporter.ImportResult result = adventureImporter.importAdventure(json);
        try {
            // flush so a failing INSERT surfaces here, not at commit time after this catch
            authorRepository.saveAndFlush(new AdventureAuthor(result.adventureId(), user));
        } catch (RuntimeException e) {
            // MongoDB and MySQL cannot share a transaction: don't leave an author-less adventure behind
            adventureService.deleteAdventure(result.adventureId());
            throw e;
        }
        AdventureSummary adventure = findSummary(result.adventureId()).orElseThrow(
                () -> new IllegalStateException("Imported adventure vanished: " + result.adventureId()));
        return new ImportedAdventure(adventure, result.builderVersionDiffers());
    }

    /** The largest adventure file {@link #importAdventure} accepts, in bytes. */
    public long getMaxImportBytes() {
        return adventureImporter.getMaxBytes();
    }

    /**
     * Deletes the adventure from MongoDB and removes all author/player assignments from MySQL.
     * Requires ADMIN role or AUTHOR ownership.
     */
    @Transactional
    public void deleteAdventure(String adventureId, UserData user) {
        if (!canWrite(adventureId, user)) {
            throw new AccessDeniedException("No write access to adventure: " + adventureId);
        }
        authorRepository.deleteByAdventureId(adventureId);
        playerRepository.deleteByIdAdventureId(adventureId);
        adventureService.deleteAdventure(adventureId);
    }

    // -------------------------------------------------------------------------
    // Assignment management (ADMIN only — callers must verify the role)
    // -------------------------------------------------------------------------

    /**
     * Assigns an AUTHOR to an adventure that currently has none.
     * Throws if the adventure already has an author.
     */
    @Transactional
    public void assignAuthor(String adventureId, UserData newAuthor) {
        if (authorRepository.existsByAdventureId(adventureId)) {
            throw new IllegalStateException(
                    "Adventure %s already has an author".formatted(adventureId));
        }
        authorRepository.save(new AdventureAuthor(adventureId, newAuthor));
    }

    @Transactional
    public void reassignAuthor(String adventureId, UserData newAuthor) {
        authorRepository.deleteByAdventureId(adventureId);
        authorRepository.save(new AdventureAuthor(adventureId, newAuthor));
    }

    @Transactional
    public void removeAuthor(String adventureId) {
        authorRepository.deleteByAdventureId(adventureId);
    }

    @Transactional
    public void assignPlayer(String adventureId, UserData player) {
        if (!playerRepository.existsByIdAdventureIdAndUser(adventureId, player)) {
            playerRepository.save(new AdventurePlayer(adventureId, player));
        }
    }

    @Transactional
    public void removePlayer(String adventureId, UserData player) {
        playerRepository.deleteByIdAdventureIdAndUser(adventureId, player);
    }

    // -------------------------------------------------------------------------
    // Assignment queries
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Optional<UserData> findAuthorForAdventure(String adventureId) {
        return authorRepository.findByAdventureId(adventureId)
                               .map(AdventureAuthor::getUser);
    }

    @Transactional(readOnly = true)
    public List<UserData> findPlayersForAdventure(String adventureId) {
        return playerRepository.findByIdAdventureId(adventureId).stream()
                               .map(AdventurePlayer::getUser)
                               .collect(java.util.stream.Collectors.toList());
    }

    /** Returns a map of adventureId → author username for all assigned adventures. */
    @Transactional(readOnly = true)
    public Map<String, String> getAuthorNamesByAdventureId() {
        return authorRepository.findAll().stream()
                               .collect(java.util.stream.Collectors.toMap(
                                       AdventureAuthor::getAdventureId,
                                       a -> a.getUser().getUsername()));
    }

    // -------------------------------------------------------------------------
    // Filtered adventure lists
    // -------------------------------------------------------------------------

    /**
     * Returns all adventures visible to the given user:
     * - ADMIN  → all adventures
     * - AUTHOR → adventures they authored
     * - PLAYER → adventures they were assigned to
     * A user with multiple roles gets the union (most permissive wins).
     */
    public List<AdventureSummary> getAdventuresForUser(UserData user) {
        if (user.getRoles().contains(Role.ADMIN)) {
            return adventureService.getAdventureSummaries();
        }

        List<String> ids = authoredIds(user);

        playerRepository.findByUser(user).stream()
                        .map(AdventurePlayer::getAdventureId)
                        .filter(id -> !ids.contains(id))
                        .forEach(ids::add);

        return adventureService.getAdventureSummaries(ids);
    }

    /** Returns the adventures the given user can write: all for an ADMIN, otherwise those the user authored. */
    public List<AdventureSummary> getEditableAdventuresForUser(UserData user) {
        if (user.getRoles().contains(Role.ADMIN)) {
            return adventureService.getAdventureSummaries();
        }
        return adventureService.getAdventureSummaries(authoredIds(user));
    }

    private List<String> authoredIds(UserData user) {
        return authorRepository.findByUser(user).stream()
                               .map(AdventureAuthor::getAdventureId)
                               .collect(java.util.stream.Collectors.toList());
    }
}
