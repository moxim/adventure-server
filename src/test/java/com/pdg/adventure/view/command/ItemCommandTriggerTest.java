package com.pdg.adventure.view.command;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.pdg.adventure.model.*;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.component.ResetBackSaveView;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

/** A command of an item is about the item: its noun and adjective are the item's, whatever the author does. */
class ItemCommandTriggerTest extends BrowserlessTest {

    private Word stroke;
    private Word noun;
    private Word adjective;
    private ItemData cat;
    private CommandEditorView view;

    @BeforeEach
    void setUp() {
        AdventureAccessService accessService = mock(AdventureAccessService.class);
        UserData user = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));

        VocabularyData vocabulary = new VocabularyData();
        cat = TestSupporter.createItem("cat", "cat", vocabulary);
        noun = cat.getDescriptionData().getNoun();
        stroke = vocabulary.createWord("stroke", Word.Type.VERB);
        adjective = vocabulary.createWord("black", Word.Type.ADJECTIVE);
        cat.getDescriptionData().setAdjective(adjective);
        AdventureData adventure = TestSupporter.createAdventure("adventure-1", vocabulary,
                                                                TestSupporter.createLocation("location-1", cat));
        when(accessService.findEditableAdventureById(eq("adventure-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
        view = new CommandEditorView(mock(AdventureService.class), accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resettingANewCommand_keepsTheItemsWords() {
        enter(null);
        view.getVerbSelector().setValue(stroke);

        reset();

        assertThat(view.getVerbSelector().getValue()).isNull();
        assertShowsTheItemsWords();
        assertSavesTheItemsWords();
    }

    @Test
    void deletingTheLastCommand_keepsTheItemsWords() {
        CommandData only = new CommandData(new CommandDescriptionData(stroke, adjective, noun));
        cat.getCommandProviderData().add(only);
        enter(cat.getCommandProviderData().findChainIdContaining(only).orElseThrow());

        view.deleteCommandFromChain(only);

        assertThat(view.getVerbSelector().getValue()).isNull();
        assertShowsTheItemsWords();
        assertSavesTheItemsWords();
    }

    @Test
    void resettingACommandStoredWithOtherWords_keepsTheItemsWords() {
        // the item got its adjective after the command was saved
        CommandData old = new CommandData(new CommandDescriptionData(stroke, null, noun));
        cat.getCommandProviderData().add(old);
        enter(cat.getCommandProviderData().findChainIdContaining(old).orElseThrow());

        reset();

        assertShowsTheItemsWords();
    }

    private void enter(String aCommandIdOrNull) {
        RouteParameters item = new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"),
                new RouteParam(RouteIds.ITEM_ID.getValue(), "cat"));
        RouteParameters command = new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adventure-1"),
                new RouteParam(RouteIds.ITEM_ID.getValue(), "cat"),
                new RouteParam(RouteIds.COMMAND_ID.getValue(), String.valueOf(aCommandIdOrNull)));
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getLocation()).thenReturn(new Location(""));
        when(event.getRouteParameters()).thenReturn(aCommandIdOrNull == null ? item : command);
        view.beforeEnter(event);
    }

    private void reset() {
        Button reset = descendants(view).filter(ResetBackSaveView.class::isInstance).map(ResetBackSaveView.class::cast)
                                        .findFirst().orElseThrow().getReset();
        assertThat(reset.isEnabled()).isTrue();
        reset.click();
    }

    private void assertShowsTheItemsWords() {
        assertThat(view.getNounSelector().getValue()).isEqualTo(noun);
        assertThat(view.getAdjectiveSelector().getValue()).isEqualTo(adjective);
    }

    private void assertSavesTheItemsWords() {
        view.getVerbSelector().setValue(stroke);
        try (MockedStatic<HistoryNavigation> _ = mockStatic(HistoryNavigation.class)) {
            assertThat(view.save()).isTrue();
        }
        CommandDescriptionData saved = cat.getCommandProviderData().getAvailableCommands().values().iterator().next()
                                          .getCommands().getFirst().getCommandDescription();
        assertThat(saved.getCommandSpecification()).isEqualTo("stroke|black|cat");
    }

    private static Stream<Component> descendants(Component aComponent) {
        return aComponent.getChildren().flatMap(child -> Stream.concat(Stream.of(child), descendants(child)));
    }
}
