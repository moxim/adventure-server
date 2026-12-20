package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;

import java.util.List;

/** Test helper: the labels an {@link ActionSelector} offers. */
public final class ActionSelectorProbe {

    public static final String DO_ALL_LABEL = "Do All";

    private ActionSelectorProbe() {
    }

    @SuppressWarnings("unchecked")
    public static List<String> labels(ActionSelector aSelector) {
        ComboBox<Object> combo = (ComboBox<Object>) aSelector.getChildren().filter(ComboBox.class::isInstance)
                                                             .findFirst().orElseThrow();
        return combo.getListDataView().getItems().map(combo.getItemLabelGenerator()::apply).toList();
    }
}
