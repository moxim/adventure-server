package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;

import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.action.InkActionData;

/** Editor component for InkActionData: the colour of everything the game writes from then on. */
public class InkActionEditor extends AbstractColourActionEditor<InkActionData> {
    private static final String COLOR = "color";

    private final Span onLight = sample();
    private final Span onDark = sample();

    public InkActionEditor(InkActionData actionData, AdventureData adventureData) {
        super(actionData);
    }

    @Override
    String title() {
        return "Ink Action";
    }

    @Override
    String descriptionText() {
        return "Everything the game writes from now on is in this colour. Text already on the screen keeps its own.";
    }

    @Override
    String storedColour() {
        return actionData.getColour();
    }

    @Override
    void setStoredColour(String aColour) {
        actionData.setColour(aColour);
    }

    @Override
    List<Component> preview() {
        onLight.getStyle().set("background-color", "#FFFFFF");
        onDark.getStyle().set("background-color", "#1A1A1A");
        Span hint = new Span("Players can switch between light and dark mode. Set Paper as well, so that your colour "
                             + "is always easy to read.");
        hint.getStyle().set(COLOR, "var(--lumo-secondary-text-color)");
        return List.of(onLight, onDark, hint);
    }

    @Override
    void updatePreview(GameColour aColour) {
        String colour = aColour == null ? null : aColour.hex();
        onLight.getStyle().set(COLOR, colour);
        onDark.getStyle().set(COLOR, colour);
    }
}
