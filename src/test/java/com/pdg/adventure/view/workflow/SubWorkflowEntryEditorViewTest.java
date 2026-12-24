package com.pdg.adventure.view.workflow;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.view.command.action.ActionSelectorProbe;
import com.pdg.adventure.view.command.action.ActionSelector;
import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.SubWorkflowData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.view.command.condition.ConditionSelector;
import com.pdg.adventure.view.command.condition.ConditionSelectorProbe;
import com.pdg.adventure.view.support.RouteIds;

class SubWorkflowEntryEditorViewTest extends BrowserlessTest {

    private AdventureService adventureService;
    private SubWorkflowEntryEditorView view;
    private AdventureData adventure;
    private SubWorkflowData wizard;
    private CommandData wave;
    private CommandData wordless;

    @BeforeEach
    void setUp() {
        adventureService = mock(AdventureService.class);
        AdventureAccessService accessService = mock(AdventureAccessService.class);
        UserData testUser = new UserData();
        testUser.setUsername("test-author");
        testUser.setRoles(Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(testUser, null, testUser.getAuthorities()));

        adventure = new AdventureData();
        adventure.setId("adv-1");
        adventure.setTitle("The Demo");
        adventure.setLocationData(new HashMap<>());
        wave = new CommandData(new CommandDescriptionData("wave||"));
        wordless = new CommandData(new CommandDescriptionData("||"));
        wizard = new SubWorkflowData();
        wizard.setName("wizard");
        wizard.getCommands().addAll(List.of(wave, wordless));
        adventure.getWorkflowData().getSubWorkflows().add(wizard);
        when(accessService.findEditableAdventureById(eq("adv-1"), any(UserData.class))).thenReturn(Optional.of(adventure));

        view = new SubWorkflowEntryEditorView(adventureService, accessService);
        UI.getCurrent().add(view);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private BeforeEnterEvent enter(String aSubWorkflowId, String aCommandIdOrNull) {
        RouteParam adventureParam = new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1");
        RouteParam tableParam = new RouteParam(RouteIds.SUB_WORKFLOW_ID.getValue(), aSubWorkflowId);
        BeforeEnterEvent event = mock(BeforeEnterEvent.class);
        when(event.getRouteParameters()).thenReturn(aCommandIdOrNull == null
                ? new RouteParameters(adventureParam, tableParam)
                : new RouteParameters(adventureParam, tableParam,
                                      new RouteParam(RouteIds.COMMAND_ID.getValue(), aCommandIdOrNull)));
        view.beforeEnter(event);
        return event;
    }

    @Test
    void theTitle_saysNewForANewEntry() {
        enter(wizard.getId(), null);

        assertThat(view.getPageTitle()).isEqualTo("New Sub-workflow entry");
        assertThat(find(Button.class, view).withText("Save Sub-workflow entry").single()).isNotNull();
    }

    @Test
    void theTitle_namesTheWordsOfAnExistingEntry() {
        enter(wizard.getId(), wave.getId());

        assertThat(view.getPageTitle()).isEqualTo("Edit Sub-workflow entry: wave");
    }

    @Test
    void theTitle_ofAnEntryWithoutAnyWord_hasNoColon() {
        enter(wizard.getId(), wordless.getId());

        assertThat(view.getPageTitle()).isEqualTo("Edit Sub-workflow entry");
    }

    @Test
    void theHelpText_saysWhenTheWordsCount() {
        assertThat(find(Span.class, view).all()).extracting(Span::getText).contains(
                "The words are matched when the table is called from a typed command, and ignored when it is " +
                "called from Workflow I or II. All three are optional.");
    }

    @Test
    void aNewEntryWithoutAVerb_isAppendedAtTheEnd() {
        enter(wizard.getId(), null);

        assertThat(view.getVerbSelector().isRequired()).isFalse();
        assertThat(view.persistCommand()).isTrue();

        assertThat(wizard.getCommands()).hasSize(3).startsWith(wave, wordless);
        assertThat(adventure.getWorkflowData().getCommands()).isEmpty();
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void savingTheFirstEntry_keepsItFirst() {
        enter(wizard.getId(), wave.getId());

        assertThat(view.persistCommand()).isTrue();

        assertThat(wizard.getCommands()).containsExactly(wave, wordless);
        verify(adventureService).saveAdventureData(adventure);
    }

    @Test
    void theNounList_offersTheWildcard() {
        enter(wizard.getId(), null);

        assertThat(view.getNounSelector().getListDataView().getItems().toList())
                .extracting(Word::getText)
                .contains("~");
    }

    @Test
    void clicked_isOffered_becauseWorkflowTwoMayCall() {
        enter(wizard.getId(), null);

        ConditionSelector selector = find(ConditionSelector.class, view).single();
        assertThat(ConditionSelectorProbe.labels(selector)).contains(ConditionSelectorProbe.CLICKED_LABEL);
    }

    // A restored session must still know the table. The whole editor cannot be serialized here to show it: the
    // condition selector of the shared entry editor holds a type that is not serializable. So this pins the fields.
    @Test
    void noFieldOfItsOwn_isLostWithTheSession() {
        assertThat(SubWorkflowEntryEditorView.class.getDeclaredFields())
                .filteredOn(field -> !Modifier.isStatic(field.getModifiers()))
                .isNotEmpty()
                .noneMatch(field -> Modifier.isTransient(field.getModifiers()));
    }

    @Test
    void anUnknownTableId_forwardsToTheSubWorkflows() {
        BeforeEnterEvent event = enter("gone", null);

        verify(event).forwardTo(SubWorkflowsMenuView.class, new RouteParameters(
                new RouteParam(RouteIds.ADVENTURE_ID.getValue(), "adv-1")));
    }

    @Test
    void doAll_isOffered() {
        enter(wizard.getId(), null);

        assertThat(ActionSelectorProbe.labels(find(ActionSelector.class, view).single()))
                .contains(ActionSelectorProbe.DO_ALL_LABEL);
    }
}
