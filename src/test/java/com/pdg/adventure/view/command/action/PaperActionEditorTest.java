package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.PaperActionData;

class PaperActionEditorTest extends ColourActionEditorContract {

    private PaperActionData data;

    @Override
    AbstractColourActionEditor<?> editorFor(String aStoredColour) {
        data = new PaperActionData();
        data.setColour(aStoredColour);
        PaperActionEditor editor = new PaperActionEditor(data, new AdventureData());
        editor.initialize();
        return editor;
    }

    @Override
    String storedColour() {
        return data.getColour();
    }

    @Test
    void thePreview_showsReadableTextOnThePaper() {
        AbstractColourActionEditor<?> editor = editorFor("#0000FF");
        Span sample = all(editor).filter(Span.class::isInstance).map(Span.class::cast)
                                 .filter(span -> "You are in the great hall.".equals(span.getText()))
                                 .findFirst().orElseThrow();

        assertThat(sample.getStyle().get("background-color")).isEqualTo("#0000FF");
        assertThat(sample.getStyle().get("color")).isEqualTo("#FFFFFF");

        field(editor).setValue("Default");
        assertThat(sample.getStyle().get("background-color")).isNull();
        assertThat(sample.getStyle().get("color")).isNull();
    }
}
