package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;

import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.action.PaperActionData;

/** Editor component for PaperActionData: the background of the play area, behind text and picture. */
public class PaperActionEditor extends AbstractColourActionEditor<PaperActionData> {
    private final Span onPaper = sample();

    public PaperActionEditor(PaperActionData actionData, AdventureData adventureData) {
        super(actionData);
    }

    @Override
    String title() {
        return "Paper Action";
    }

    @Override
    String descriptionText() {
        return "The background behind the text and the picture has this colour from now on. Text without an Ink of its "
               + "own is shown in black or white, whichever is easier to read.";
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
        return List.of(onPaper);
    }

    @Override
    void updatePreview(GameColour aColour) {
        onPaper.getStyle().set("background-color", aColour == null ? null : aColour.hex())
               .set("color", aColour == null ? null : aColour.readableInk().hex());
    }
}
