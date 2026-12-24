package com.pdg.adventure.server.security.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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

/** Anna wrote "own"; Bob wrote "played", to which Anna is assigned as a player. */
class AdventureAccessServiceEditableTest {

    private AdventureAccessService accessService;
    private UserData anna;
    private UserData admin;

    @BeforeEach
    void setUp() {
        anna = user("anna-id", Role.AUTHOR);
        UserData bob = user("bob-id", Role.AUTHOR);
        admin = user("admin-id", Role.ADMIN);

        AdventureAuthorRepository authorRepository = mock(AdventureAuthorRepository.class);
        AdventureAuthor annasOwn = new AdventureAuthor("own", anna);
        AdventureAuthor bobsOwn = new AdventureAuthor("played", bob);
        AdventurePlayer annaPlays = new AdventurePlayer("played", anna);
        when(authorRepository.findByAdventureId("own")).thenReturn(Optional.of(annasOwn));
        when(authorRepository.findByAdventureId("played")).thenReturn(Optional.of(bobsOwn));
        when(authorRepository.findByUser(anna)).thenReturn(List.of(annasOwn));

        AdventurePlayerRepository playerRepository = mock(AdventurePlayerRepository.class);
        when(playerRepository.existsByIdAdventureIdAndUser("played", anna)).thenReturn(true);
        when(playerRepository.findByUser(anna)).thenReturn(List.of(annaPlays));

        AdventureService adventureService = mock(AdventureService.class);
        when(adventureService.findAdventureById(anyString())).thenReturn(Optional.of(new AdventureData()));
        when(adventureService.getAdventureSummaries()).thenReturn(List.of(summary("own"), summary("played")));
        when(adventureService.getAdventureSummaries(any())).thenAnswer(invocation -> {
            Collection<String> ids = invocation.getArgument(0);
            return ids.stream().map(AdventureAccessServiceEditableTest::summary).toList();
        });

        accessService = new AdventureAccessService(adventureService, mock(AdventureDuplicator.class),
                                                   mock(AdventureExporter.class), mock(AdventureImporter.class),
                                                   authorRepository, playerRepository);
    }

    @Test
    void anAuthorCannotLoadForEditingWhatTheyOnlyPlay() {
        assertThat(accessService.findEditableAdventureById("played", anna)).isEmpty();
        assertThat(accessService.findAdventureById("played", anna)).isPresent();
    }

    @Test
    void theOwnerAndAnAdminCanLoadForEditing() {
        assertThat(accessService.findEditableAdventureById("own", anna)).isPresent();
        assertThat(accessService.findEditableAdventureById("played", admin)).isPresent();
    }

    @Test
    void theEditableAdventuresOfAnAuthorAreTheirOwn_whileTheyStillSeeWhatTheyPlay() {
        assertThat(accessService.getEditableAdventuresForUser(anna)).extracting(AdventureSummary::id)
                .containsExactly("own");
        assertThat(accessService.getAdventuresForUser(anna)).extracting(AdventureSummary::id)
                .containsExactly("own", "played");
    }

    @Test
    void anAdminCanEditEveryAdventure() {
        assertThat(accessService.getEditableAdventuresForUser(admin)).extracting(AdventureSummary::id)
                .containsExactly("own", "played");
    }

    private static AdventureSummary summary(String anId) {
        return new AdventureSummary(anId, anId, "", true);
    }

    // UserData has no id setter (ids are generated on persist), so stub the two getters the access checks read
    private static UserData user(String anId, Role aRole) {
        UserData user = mock(UserData.class);
        when(user.getId()).thenReturn(anId);
        when(user.getRoles()).thenReturn(Set.of(aRole));
        return user;
    }
}
