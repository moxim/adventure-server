package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.select.Select;

import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ThingData;
import com.pdg.adventure.model.action.DoAllActionData;
import com.pdg.adventure.model.action.DoAllScope;

/** Editor for Do All: which items the typed command is repeated for, and for the last choice the place they are in. */
public class DoAllActionEditor extends ActionEditorComponent<DoAllActionData> {

    private final AdventureData adventureData;
    private final DoAllActionData doAllActionData;
    private Select<DoAllScope> scopeSelector;
    private ComboBox<ThingData> placeSelector;

    public DoAllActionEditor(DoAllActionData anActionData, AdventureData anAdventureData) {
        super(anActionData);
        doAllActionData = anActionData;
        adventureData = anAdventureData;
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Do All Action");
        Span description = new Span("Run the typed command again for every item that fits: \"take all\" becomes "
                                    + "\"take lamp\", \"take coin\" and so on. Other items are passed over, and so is "
                                    + "the one named second, as in \"take all except lamp\".");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        scopeSelector = new Select<>();
        scopeSelector.setLabel("Which things");
        scopeSelector.setItems(DoAllScope.values());
        scopeSelector.setItemLabelGenerator(DoAllActionEditor::label);
        scopeSelector.setWidthFull();
        scopeSelector.setValue(doAllActionData.getScope());

        List<ThingData> places = PlaceChoices.of(adventureData);
        placeSelector = new ComboBox<>("Location or container");
        placeSelector.setItems(places);
        placeSelector.setItemLabelGenerator(place -> PlaceChoices.label(adventureData, place));
        placeSelector.setPlaceholder("Select location or container");
        placeSelector.setWidthFull();
        placeSelector.setRequired(true);
        placeSelector.setVisible(needsPlace());
        places.stream().filter(place -> place.getId().equals(doAllActionData.getContainerId())).findFirst()
              .ifPresent(placeSelector::setValue);

        placeSelector.addValueChangeListener(
                e -> doAllActionData.setContainerId(e.getValue() == null ? null : e.getValue().getId()));
        scopeSelector.addValueChangeListener(e -> {
            doAllActionData.setScope(e.getValue());
            placeSelector.setVisible(needsPlace());
            if (!needsPlace()) {
                placeSelector.clear();
                placeSelector.setInvalid(false);
                doAllActionData.setContainerId(null);
            }
        });

        add(title, description, scopeSelector, placeSelector);
    }

    private boolean needsPlace() {
        return doAllActionData.getScope() == DoAllScope.INSIDE;
    }

    @Override
    public boolean validate() {
        boolean valid = !needsPlace() || placeSelector.getValue() != null;
        placeSelector.setErrorMessage("Please select a location or container");
        placeSelector.setInvalid(!valid);
        return valid;
    }

    @Override
    public String getActionSummary() {
        if (!needsPlace()) {
            return label(doAllActionData.getScope());
        }
        ThingData place = placeSelector == null ? null : placeSelector.getValue();
        return "Things in " + (place == null ? "?" : PlaceChoices.label(adventureData, place));
    }

    private static String label(DoAllScope aScope) {
        return switch (aScope) {
            case HERE -> "Things here that can be picked up";
            case DROPPABLE -> "Carried things that can be dropped";
            case WEARABLE -> "Carried things that can be worn";
            case WORN -> "Worn things";
            case INSIDE -> "Things in a certain place that can be picked up";
        };
    }
}
