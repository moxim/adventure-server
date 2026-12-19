package com.pdg.adventure.view.adventure;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RunTakeoverTest extends BrowserlessTest {

    private final AtomicInteger takeOvers = new AtomicInteger();
    private final AtomicInteger backs = new AtomicInteger();
    private final RunTakeover takeover = new RunTakeover(takeOvers::incrementAndGet, backs::incrementAndGet);

    @Test
    void offeredBeforeAttach_opensOnAttachOnce() {
        takeover.offer(false);
        assertThat(find(ConfirmDialog.class).exists()).isFalse();

        takeover.viewAttached();
        assertThat(find(ConfirmDialog.class).all()).hasSize(1);

        find(ConfirmDialog.class).single().close();
        takeover.viewAttached();
        assertThat(find(ConfirmDialog.class).exists()).as("a second attach opens nothing").isFalse();
    }

    @Test
    void offeredWhileAttached_opensNow() {
        takeover.offer(true);

        ConfirmDialog dialog = find(ConfirmDialog.class).single();
        assertThat(dialog.getElement().getProperty("header")).isEqualTo("Game already running");

        takeover.viewAttached();
        assertThat(find(ConfirmDialog.class).all()).as("not opened twice").hasSize(1);
    }

    @Test
    void confirmAndBack_callTheirAction() {
        takeover.offer(true);
        test(find(ConfirmDialog.class).single()).confirm();
        assertThat(takeOvers).hasValue(1);
        assertThat(backs).hasValue(0);

        takeover.offer(true);
        test(find(ConfirmDialog.class).single()).cancel();
        assertThat(takeOvers).hasValue(1);
        assertThat(backs).hasValue(1);
    }
}
