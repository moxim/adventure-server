package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ClickMode;
import com.pdg.adventure.model.action.ClickModeActionData;

/**
 * Editor component for ClickModeActionData: the author picks ON or OFF, which decides whether the game
 * accepts clicks on the picture.
 */
public class ClickModeActionEditor extends ActionEditorComponent<ClickModeActionData> {
    private final ClickModeActionData clickModeActionData;
    private ComboBox<ClickMode> modeSelector;

    public ClickModeActionEditor(ClickModeActionData actionData, AdventureData adventureData) {
        super(actionData);
        this.clickModeActionData = actionData;
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("ClickMode Action");
        Span description = new Span("Decide whether the player can click the picture. A game starts with OFF, so "
                                    + "Clicked conditions need an ON first.");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        modeSelector = new ComboBox<>("Mode");
        modeSelector.setItems(ClickMode.values());
        modeSelector.setItemLabelGenerator(ClickModeActionEditor::label);
        modeSelector.setPlaceholder("Select a mode");
        modeSelector.setWidthFull();
        modeSelector.setRequired(true);
        modeSelector.setValue(clickModeActionData.getMode());
        modeSelector.addValueChangeListener(e -> clickModeActionData.setMode(e.getValue()));

        add(title, description, modeSelector);
    }

    @Override
    public boolean validate() {
        boolean valid = modeSelector.getValue() != null;
        if (!valid) {
            modeSelector.setErrorMessage("Please select a mode");
        }
        modeSelector.setInvalid(!valid);
        return valid;
    }

    @Override
    public String getActionSummary() {
        ClickMode selected = modeSelector == null ? null : modeSelector.getValue();
        return selected == null ? "(none)" : selected.name();
    }

    private static String label(ClickMode aMode) {
        return switch (aMode) {
            case ON -> "ON: a click on the picture runs Workflow II";
            case OFF -> "OFF: clicks on the picture are ignored";
        };
    }
}
