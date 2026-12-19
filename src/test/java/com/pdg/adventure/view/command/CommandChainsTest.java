package com.pdg.adventure.view.command;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.CommandChainData;
import com.pdg.adventure.model.CommandData;
import com.pdg.adventure.model.CommandProviderData;
import com.pdg.adventure.model.Word;
import com.pdg.adventure.model.basic.CommandDescriptionData;

/** Where a saved command goes in its table, and how a chain is reordered and emptied. */
class CommandChainsTest {

    private final Word go = new Word("go", Word.Type.VERB);
    private final Word take = new Word("take", Word.Type.VERB);
    private final Word north = new Word("north", Word.Type.NOUN);
    private CommandProviderData table;

    @BeforeEach
    void setUp() {
        table = new CommandProviderData();
    }

    private CommandData goNorth() {
        return new CommandData(new CommandDescriptionData(go, null, north));
    }

    private CommandChainData chainOf(CommandData aCommand) {
        return table.getAvailableCommands().get(table.findChainIdContaining(aCommand).orElseThrow());
    }

    @Test
    void put_keepsTheChainWhenTheTriggerChanges() {
        CommandData first = goNorth();
        CommandData second = goNorth();
        table.add(first);
        table.add(second);
        String chainId = table.findChainIdContaining(first).orElseThrow();
        first.setCommandDescription(new CommandDescriptionData(take, null, north));

        String id = CommandChains.put(table, chainId, first);

        assertThat(id).isEqualTo(chainId);
        assertThat(table.getAvailableCommands()).hasSize(1);
        assertThat(table.getAvailableCommands().get(chainId).getCommands()).containsExactly(first, second);
    }

    @Test
    void put_joinsAChainWithTheSameTrigger() {
        CommandData first = goNorth();
        table.add(first);
        CommandData second = goNorth();

        String id = CommandChains.put(table, null, second);

        assertThat(id).isEqualTo(table.findChainIdContaining(first).orElseThrow());
        assertThat(chainOf(first).getCommands()).containsExactly(first, second);
    }

    @Test
    void put_startsAChainForANewTrigger() {
        table.add(goNorth());
        CommandData takeNorth = new CommandData(new CommandDescriptionData(take, null, north));

        String id = CommandChains.put(table, null, takeNorth);

        assertThat(table.getAvailableCommands()).hasSize(2);
        assertThat(table.getAvailableCommands().get(id).getCommands()).containsExactly(takeNorth);
    }

    @Test
    void move_reorders() {
        CommandData first = goNorth();
        CommandData second = goNorth();
        CommandData third = goNorth();
        table.add(first);
        table.add(second);
        table.add(third);
        CommandChainData chain = chainOf(first);

        assertThat(CommandChains.move(chain, second, -1)).isEqualTo(OptionalInt.of(0));
        assertThat(chain.getCommands()).containsExactly(second, first, third);
        assertThat(CommandChains.move(chain, second, 2)).isEqualTo(OptionalInt.of(2));
        assertThat(chain.getCommands()).containsExactly(first, third, second);
    }

    @Test
    void move_stopsAtBothEnds() {
        CommandData first = goNorth();
        CommandData second = goNorth();
        table.add(first);
        table.add(second);
        CommandChainData chain = chainOf(first);

        assertThat(CommandChains.move(chain, first, -1)).isEmpty();
        assertThat(CommandChains.move(chain, second, 1)).isEmpty();
        assertThat(CommandChains.move(chain, goNorth(), 1)).isEmpty();
        assertThat(chain.getCommands()).containsExactly(first, second);
    }

    @Test
    void remove_keepsTheSiblings() {
        CommandData first = goNorth();
        CommandData second = goNorth();
        table.add(first);
        table.add(second);
        String chainId = table.findChainIdContaining(first).orElseThrow();

        boolean gone = CommandChains.remove(table, chainId, first);

        assertThat(gone).isFalse();
        assertThat(table.getAvailableCommands().get(chainId).getCommands()).containsExactly(second);
    }

    @Test
    void remove_dropsAnEmptyChain() {
        CommandData only = goNorth();
        table.add(only);
        String chainId = table.findChainIdContaining(only).orElseThrow();

        boolean gone = CommandChains.remove(table, chainId, only);

        assertThat(gone).isTrue();
        assertThat(table.getAvailableCommands()).doesNotContainKey(chainId);
    }
}
