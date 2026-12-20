package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pdg.adventure.api.Containable;
import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
class CreateActionTest {

    @Mock private Containable thing;
    @Mock private Container container;
    @Mock private GameContext gameContext;

    @Test
    void execute_onSuccess_addsThingAndSetsResultMessage() {
        when(container.place(thing)).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS));
        when(gameContext.playerNoticesChangeIn(container)).thenReturn(true);
        when(thing.getEnrichedShortDescription()).thenReturn("a torch");
        when(container.getStrippedBasicDescription()).thenReturn("room");

        ExecutionResult result = new CreateAction(thing, () -> container, gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).contains("A torch").contains("room");
        verify(container).place(thing);
    }

    @Test
    void execute_whenThePlayerCannotNotice_addsThingWithoutAMessage() {
        when(container.place(thing)).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS));
        when(gameContext.playerNoticesChangeIn(container)).thenReturn(false);

        ExecutionResult result = new CreateAction(thing, () -> container, gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(result.getResultMessage()).isEmpty();
        verify(container).place(thing);
    }

    @Test
    void execute_onFailure_returnsContainerResult() {
        when(container.place(thing)).thenReturn(new CommandExecutionResult(ExecutionResult.State.FAILURE, "Container full"));

        ExecutionResult result = new CreateAction(thing, () -> container, gameContext).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
    }

    @Test
    void aStatueCreatedWhereItAlreadyIs_staysThere() {
        GenericContainer garden = new GenericContainer(new DescriptionProvider("garden"), 10);
        Item statue = new Item(new DescriptionProvider("statue"), false);
        garden.place(statue);

        ExecutionResult result = new CreateAction(statue, () -> garden, new GameContext()).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        assertThat(garden.getContents()).containsExactly(statue);
        assertThat(statue.getParentContainer()).isSameAs(garden);
    }

    /** What an author puts into a location at the start may be more than its limit. */
    @Test
    void createdWhereItAlreadyIs_inAnOverfullPlace_itStaysThere() {
        GenericContainer garden = new GenericContainer(new DescriptionProvider("garden"), 10);
        Item statue = new Item(new DescriptionProvider("statue"), true);
        Item gnome = new Item(new DescriptionProvider("gnome"), true);
        garden.add(statue);
        garden.add(gnome);
        garden.setMaxSize(1);

        new CreateAction(statue, () -> garden, new GameContext()).execute();

        assertThat(garden.getContents()).containsExactlyInAnyOrder(statue, gnome);
        assertThat(statue.getParentContainer()).isSameAs(garden);
    }
}
