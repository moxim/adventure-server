package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.model.action.AutoTake2ActionData;

/** Editor for AutoTake2: the place out of which the item the player named is taken. */
public class AutoTake2ActionEditor extends ActionEditorComponent<AutoTake2ActionData> {

    private final AdventureData adventureData;
    private final AutoTake2ActionData takeActionData;
    private ComboBox<ThingData> placeSelector;

    public AutoTake2ActionEditor(AutoTake2ActionData anActionData, AdventureData anAdventureData) {
        super(anActionData);
        takeActionData = anActionData;
        adventureData = anAdventureData;
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("AutoTake2 Action");
        Span description = new Span("The player takes the item they named out of the place you choose, for example "
                                    + "\"take coin out of bag\". The item is found from the noun of the player's input, "
                                    + "so it can serve every item at once.");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        List<ThingData> places = PlaceChoices.of(adventureData);
        placeSelector = new ComboBox<>("Location or container");
        placeSelector.setItems(places);
        placeSelector.setItemLabelGenerator(place -> PlaceChoices.label(adventureData, place));
        placeSelector.setPlaceholder("Select location or container");
        placeSelector.setWidthFull();
        placeSelector.setRequired(true);
        places.stream().filter(place -> place.getId().equals(takeActionData.getContainerId())).findFirst()
              .ifPresent(placeSelector::setValue);
        placeSelector.addValueChangeListener(
                e -> takeActionData.setContainerId(e.getValue() == null ? null : e.getValue().getId()));

        Span info = new Span("ℹ Use it in a response for the wildcard noun (~), with preconditions for the words that "
                             + "name the place. It does not check that the place is within reach.");

        add(title, description, placeSelector, info);
    }

    @Override
    public boolean validate() {
        boolean valid = placeSelector.getValue() != null;
        placeSelector.setErrorMessage("Please select a location or container");
        placeSelector.setInvalid(!valid);
        return valid;
    }

    @Override
    public String getActionSummary() {
        ThingData place = placeSelector == null ? null : placeSelector.getValue();
        return place == null ? "?" : PlaceChoices.label(adventureData, place);
    }
}
