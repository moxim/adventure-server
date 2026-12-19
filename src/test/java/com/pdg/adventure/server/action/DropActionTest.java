package com.pdg.adventure.server.action;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.pdg.adventure.api.Container;
import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.ContainerSupplier;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.storage.message.SystemMessageKey;
import com.pdg.adventure.server.support.DescriptionProvider;
import com.pdg.adventure.server.tangible.GenericContainer;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
class DropActionTest {

    @Mock private Item item;
    @Mock private Container locationContainer;

    @Test
    void execute_delegatesToMoveItemAction_movingItemToLocation() {
        when(item.getParentContainer()).thenReturn(mock(Container.class));
        when(locationContainer.getSize()).thenReturn(0);
        when(locationContainer.getMaxSize()).thenReturn(9999);
        when(item.getParentContainer().remove(item)).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS));
        when(locationContainer.add(item)).thenReturn(new CommandExecutionResult(ExecutionResult.State.SUCCESS));

        ExecutionResult result = new DropAction(item, new ContainerSupplier(locationContainer)).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.SUCCESS);
        verify(locationContainer).add(item);
    }

    @Test
    void execute_intoAFullLocation_saysSoAndLeavesTheItemCarriedAndWorn() {
        GenericContainer pocket = new GenericContainer(new DescriptionProvider("pocket"), 5);
        GenericContainer room = new GenericContainer(new DescriptionProvider("small", "room"), 0);
        Item hat = wornHatIn(pocket);

        ExecutionResult result = new DropAction(hat, new ContainerSupplier(room)).execute();

        assertThat(result.getExecutionState()).isEqualTo(ExecutionResult.State.FAILURE);
        assertThat(result.getResultMessage())
                .isEqualTo(SystemMessageKey.SM54.defaultText().formatted(room.getStrippedBasicDescription()));
        assertThat(hat.getParentContainer()).isSameAs(pocket);
        assertThat(hat.isWorn()).isTrue();
    }

    @Test
    void execute_dropsAWornItem_whichIsNoLongerWorn() {
        GenericContainer pocket = new GenericContainer(new DescriptionProvider("pocket"), 5);
        GenericContainer room = new GenericContainer(new DescriptionProvider("small", "room"), 1);
        Item hat = wornHatIn(pocket);

        ExecutionResult result = new DropAction(hat, new ContainerSupplier(room)).execute();

        assertThat(result.getResultMessage())
                .isEqualTo(SystemMessageKey.SM39.defaultText().formatted(hat.getStrippedBasicDescription()));
        assertThat(hat.getParentContainer()).isSameAs(room);
        assertThat(hat.isWorn()).isFalse();
    }

    private static Item wornHatIn(GenericContainer aPocket) {
        Item hat = new Item(new DescriptionProvider("red", "hat"), true);
        hat.setIsWearable(true);
        hat.setIsWorn(true);
        aPocket.add(hat);
        return hat;
    }
}
