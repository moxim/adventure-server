package com.pdg.adventure.view.player;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureSummary;
import com.pdg.adventure.view.support.ViewSupporter;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;

class PlayerLibraryViewTest extends BrowserlessTest {

    private AdventureAccessService accessService;
    private AdventureSummary adventure1;
    private AdventureSummary adventure2;

    @BeforeEach
    void setUp() {
        accessService = mock(AdventureAccessService.class);

        adventure1 = new AdventureSummary("adv-1", "The Demo", "", true);
        adventure2 = new AdventureSummary("adv-2", "A Second Adventure", "", false);

        UserData testUser = new UserData();
        testUser.setUsername("test-player");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        when(accessService.getAdventuresForUser(any(UserData.class))).thenReturn(List.of(adventure1, adventure2));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private PlayerLibraryView createView() {
        PlayerLibraryView view = new PlayerLibraryView(accessService);
        UI.getCurrent().add(view);
        return view;
    }

    @SuppressWarnings("unchecked")
    private Grid<AdventureSummary> theGrid(PlayerLibraryView view) {
        return (Grid<AdventureSummary>) find(Grid.class, view).single();
    }

    @Test
    void showsOnlyTheAdventuresAssignedToTheCurrentUser() {
        PlayerLibraryView view = createView();

        assertThat(test(theGrid(view)).size()).isEqualTo(2);
    }

    @Test
    void runAdventureButton_disabledUntilAnAdventureIsSelected() {
        PlayerLibraryView view = createView();
        Button runButton = find(Button.class, view).withText("Run Adventure").single();
        assertThat(runButton.isEnabled()).isFalse();

        test(theGrid(view)).select(0);

        assertThat(runButton.isEnabled()).isTrue();
    }

    @Test
    void runAdventureButton_staysDisabledWithATooltip_whenTheAdventureHasNoStartLocation() {
        PlayerLibraryView view = createView();
        Button runButton = find(Button.class, view).withText("Run Adventure").single();

        test(theGrid(view)).select(1);

        assertThat(runButton.isEnabled()).isFalse();
        assertThat(runButton.getTooltip().getText()).isEqualTo(ViewSupporter.NO_START_LOCATION_TEXT);
    }
}
