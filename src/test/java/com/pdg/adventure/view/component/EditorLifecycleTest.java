package com.pdg.adventure.view.component;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeLeaveEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;

import com.pdg.adventure.support.ExpectedLogErrors;

class EditorLifecycleTest extends BrowserlessTest {

    private static final class Note {
        private String text = "stored";

        String getText() {
            return text;
        }

        void setText(String aText) {
            text = aText;
        }
    }

    private final List<String> stored = new ArrayList<>();
    private final Note note = new Note();
    private final TextField textField = new TextField("Text");
    private EditorLifecycle<Note> lifecycle;

    @BeforeEach
    void setUp() {
        lifecycle = new EditorLifecycle<>(Note.class, "the note");
        lifecycle.binder().forField(textField).asRequired("Text is required").bind(Note::getText, Note::setText);
        lifecycle.onSave(aNote -> stored.add(aNote.getText()));
        UI.getCurrent().add(textField, lifecycle.buttons());
        lifecycle.load(note);
    }

    private Button save() {
        return lifecycle.buttons().getSave();
    }

    private Button reset() {
        return lifecycle.buttons().getReset();
    }

    private boolean asksBeforeLeaving() {
        BeforeLeaveEvent event = mock(BeforeLeaveEvent.class);
        lifecycle.beforeLeave(event);
        return !mockingDetails(event).getInvocations().isEmpty();
    }

    @Test
    void aLoadedForm_isClean() {
        assertThat(save().isEnabled()).isFalse();
        assertThat(reset().isEnabled()).isFalse();
        assertThat(lifecycle.isDirty()).isFalse();
        assertThat(asksBeforeLeaving()).isFalse();
    }

    @Test
    void aValidChange_enablesSaveAndReset() {
        test(textField).setValue("typed");

        assertThat(save().isEnabled()).isTrue();
        assertThat(reset().isEnabled()).isTrue();
        assertThat(asksBeforeLeaving()).isTrue();
    }

    @Test
    void anInvalidChange_enablesResetOnly() {
        test(textField).setValue("");

        assertThat(save().isEnabled()).isFalse();
        assertThat(reset().isEnabled()).isTrue();
    }

    @Test
    void markChanged_countsAsAChange() {
        lifecycle.markChanged();

        assertThat(lifecycle.isDirty()).isTrue();
        assertThat(save().isEnabled()).isTrue();
        assertThat(reset().isEnabled()).isTrue();
        assertThat(asksBeforeLeaving()).isTrue();
    }

    @Test
    void saveNeedsTheExtraCondition() {
        AtomicBoolean hasContent = new AtomicBoolean(false);
        lifecycle.alsoValidWhen(hasContent::get);
        test(textField).setValue("typed");

        assertThat(save().isEnabled()).isFalse();
        assertThat(lifecycle.save()).isFalse();
        assertThat(stored).isEmpty();

        hasContent.set(true);
        lifecycle.refresh();
        assertThat(save().isEnabled()).isTrue();
    }

    @Test
    void reset_bringsTheLoadedValuesBack() {
        AtomicInteger resets = new AtomicInteger();
        lifecycle.onReset(resets::incrementAndGet);
        test(textField).setValue("typed");
        lifecycle.markChanged();

        test(reset()).click();

        assertThat(textField.getValue()).isEqualTo("stored");
        assertThat(resets).hasValue(1);
        assertThat(lifecycle.isDirty()).isFalse();
        assertThat(reset().isEnabled()).isFalse();
    }

    @Test
    void save_writesTheBeanBeforeTheStep() {
        test(textField).setValue("typed");
        lifecycle.markChanged();

        test(save()).click();

        assertThat(stored).containsExactly("typed");
        assertThat(lifecycle.isDirty()).isFalse();
        assertThat(save().isEnabled()).isFalse();
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the note")
    void aFailedSave_keepsTheFormUnsaved() {
        AtomicBoolean connected = new AtomicBoolean(false);
        AtomicInteger saved = new AtomicInteger();
        lifecycle.onSaved(saved::incrementAndGet);
        lifecycle.onSave(_ -> {
            if (!connected.get()) {
                throw new IllegalStateException("no connection");
            }
        });
        test(textField).setValue("typed");

        assertThat(lifecycle.save()).isFalse();

        assertThat(test(find(Notification.class).single()).getText())
                .isEqualTo("Could not save the note: no connection");
        assertThat(textField.getValue()).isEqualTo("typed");
        assertThat(save().isEnabled()).as("the author can try again").isTrue();
        assertThat(reset().isEnabled()).as("the old values are gone").isFalse();
        assertThat(asksBeforeLeaving()).isTrue();
        assertThat(saved).hasValue(0);

        connected.set(true);
        assertThat(lifecycle.save()).isTrue();
        assertThat(lifecycle.isDirty()).isFalse();
        assertThat(saved).hasValue(1);
    }

    @Test
    @ExpectedLogErrors(from = EditorLifecycle.class, value = "Could not save the note")
    void aFailedSaveOfAMarkedChange_alsoTurnsResetOff() {
        lifecycle.onSave(_ -> {
            throw new IllegalStateException("no connection");
        });
        lifecycle.markChanged();

        lifecycle.save();

        assertThat(reset().isEnabled()).as("the old values are gone").isFalse();
        assertThat(save().isEnabled()).isTrue();
        assertThat(asksBeforeLeaving()).isTrue();
        lifecycle.markChanged();
        assertThat(reset().isEnabled()).as("a new change can be reset").isTrue();
    }

    @Test
    void thePreSaveCheck_canDeferOrRefuse() {
        List<Runnable> waiting = new ArrayList<>();
        lifecycle.checkBeforeSave(waiting::add);
        test(textField).setValue("typed");

        assertThat(lifecycle.save()).isFalse();
        assertThat(stored).isEmpty();
        assertThat(note.getText()).isEqualTo("stored");
        assertThat(lifecycle.isDirty()).isTrue();

        waiting.getFirst().run();
        assertThat(stored).containsExactly("typed");
        assertThat(lifecycle.isDirty()).isFalse();
    }

    @Test
    void aSaveThatGoesBack_doesNotAsk() {
        List<Boolean> dirtyWhenLeaving = new ArrayList<>();
        lifecycle.onSaved(() -> dirtyWhenLeaving.add(lifecycle.isDirty()));
        test(textField).setValue("typed");

        test(save()).click();

        assertThat(dirtyWhenLeaving).containsExactly(false);
    }

    @Test
    void escape_goesBackOnce() {
        AtomicInteger asked = new AtomicInteger();
        lifecycle.onBack(() -> {
            asked.incrementAndGet();
            return null;
        });

        fireShortcut(Key.ESCAPE);

        assertThat(asked).hasValue(1);
    }
}
