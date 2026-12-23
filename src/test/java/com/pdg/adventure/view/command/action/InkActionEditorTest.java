package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.action.InkActionData;

class InkActionEditorTest extends ColourActionEditorContract {

    private InkActionData data;

    @Override
    AbstractColourActionEditor<?> editorFor(String aStoredColour) {
        data = new InkActionData();
        data.setColour(aStoredColour);
        InkActionEditor editor = new InkActionEditor(data, new AdventureData());
        editor.initialize();
        return editor;
    }

    @Override
    String storedColour() {
        return data.getColour();
    }

    @Test
    void theHint_recommendsAPaper() {
        assertThat(all(editorFor(null)).filter(Span.class::isInstance).map(span -> ((Span) span).getText()))
                .contains("Players can switch between light and dark mode. Set Paper as well, so that your colour is "
                          + "always easy to read.");
    }

    @Test
    void thePreview_showsTheInkOnALightAndADarkBackground() {
        AbstractColourActionEditor<?> editor = editorFor("#FF0000");

        List<String> backgrounds = samples(editor).map(sample -> sample.getStyle().get("background-color")).toList();

        assertThat(backgrounds).containsExactly("#FFFFFF", "#1A1A1A");
        assertThat(samples(editor)).allMatch(sample -> "#FF0000".equals(sample.getStyle().get("color")));
        field(editor).setValue("Default");
        assertThat(samples(editor)).allMatch(sample -> sample.getStyle().get("color") == null);
    }

    private static java.util.stream.Stream<Span> samples(AbstractColourActionEditor<?> anEditor) {
        return all(anEditor).filter(Span.class::isInstance).map(Span.class::cast)
                            .filter(span -> "You are in the great hall.".equals(span.getText()));
    }
}
