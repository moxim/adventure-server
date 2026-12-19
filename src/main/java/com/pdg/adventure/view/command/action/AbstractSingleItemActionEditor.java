package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;

import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;

public abstract class AbstractSingleItemActionEditor<T extends ActionData>
        extends ActionEditorComponent<T> {

    protected final T typedAction;
    protected final AdventureData adventureData;

    private final String title;
    private final String descriptionText;
    private final String itemLabel;
    private final String itemPlaceholder;
    private final String itemErrorMessage;

    private ComboBox<ItemData> itemSelector;
    @Getter(AccessLevel.PACKAGE)
    private Checkbox typedItemBox;

    protected AbstractSingleItemActionEditor(
            T actionData, AdventureData adventureData,
            String title, String descriptionText,
            String itemLabel, String itemPlaceholder, String itemErrorMessage) {
        super(actionData);
        this.typedAction = actionData;
        this.adventureData = adventureData;
        this.title = title;
        this.descriptionText = descriptionText;
        this.itemLabel = itemLabel;
        this.itemPlaceholder = itemPlaceholder;
        this.itemErrorMessage = itemErrorMessage;
    }

    /** True for an action that can also work on "the item the player typed" (the ~ noun); the others have an Auto twin. */
    protected boolean offersTypedItem() {
        return false;
    }

    protected boolean currentTypedItem() {
        return false;
    }

    protected void applyTypedItem(boolean aTypedItem) {
        // only for the actions that offer it
    }

    protected abstract String currentThingId();

    protected abstract void applyThingId(String id);

    @Override
    protected final void buildUI() {
        H4 heading = new H4(title);
        Span description = new Span(descriptionText);
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        List<ItemData> allItems = AdventureContents.collectAllItems(adventureData);

        itemSelector = new ComboBox<>(itemLabel);
        itemSelector.setItems(allItems);
        itemSelector.setItemLabelGenerator(DescriptionTexts::formatDescription);
        itemSelector.setPlaceholder(itemPlaceholder);
        itemSelector.setWidthFull();
        itemSelector.setRequired(true);

        if (currentThingId() != null) {
            allItems.stream()
                    .filter(item -> item.getId().equals(currentThingId()))
                    .findFirst()
                    .ifPresent(itemSelector::setValue);
        }

        itemSelector.addValueChangeListener(
                e -> applyThingId(e.getValue() != null ? e.getValue().getId() : null));

        if (offersTypedItem()) {
            typedItemBox = new Checkbox(TypedItemBox.LABEL);
            typedItemBox.setTooltipText(TypedItemBox.TOOLTIP);
            typedItemBox.setValue(currentTypedItem());
            itemSelector.setEnabled(!currentTypedItem());
            typedItemBox.addValueChangeListener(e -> {
                applyTypedItem(e.getValue());
                itemSelector.setEnabled(!e.getValue());
                if (e.getValue()) {
                    itemSelector.clear();
                    itemSelector.setInvalid(false);
                }
            });
            add(heading, description, typedItemBox, itemSelector);
        } else {
            add(heading, description, itemSelector);
        }
    }

    @Override
    public final boolean validate() {
        boolean valid = isTyped() || itemSelector.getValue() != null;
        if (!valid) {
            itemSelector.setErrorMessage(itemErrorMessage);
            itemSelector.setInvalid(true);
        } else {
            itemSelector.setInvalid(false);
        }
        return valid;
    }

    @Override
    public final String getActionSummary() {
        if (isTyped()) return VocabularyData.WILDCARD_NOUN;
        if (itemSelector == null || itemSelector.getValue() == null) return "(none)";
        return DescriptionTexts.formatDescription(itemSelector.getValue());
    }

    private boolean isTyped() {
        return typedItemBox != null && typedItemBox.getValue();
    }
}
