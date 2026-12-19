package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;

import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.condition.PreConditionData;
import com.pdg.adventure.view.command.action.TypedItemBox;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;

public abstract class AbstractSingleItemConditionEditor<T extends PreConditionData>
        extends ConditionEditorComponent<T> {

    protected final T typedCondition;
    protected final AdventureData adventureData;
    private final String label;
    private final String placeholder;
    private final String errorMessage;
    private ComboBox<ItemData> itemSelector;
    @Getter(AccessLevel.PACKAGE)
    private Checkbox typedItemBox;

    protected AbstractSingleItemConditionEditor(T conditionData, AdventureData adventureData,
            String label, String placeholder, String errorMessage) {
        super(conditionData);
        this.typedCondition = conditionData;
        this.adventureData = adventureData;
        this.label = label;
        this.placeholder = placeholder;
        this.errorMessage = errorMessage;
    }

    protected List<ItemData> provideItems() {
        return AdventureContents.collectAllItems(adventureData);
    }

    /** True for a condition that can also test "the item the player typed" (the ~ noun). */
    protected boolean offersTypedItem() {
        return false;
    }

    protected boolean currentTypedItem() {
        return false;
    }

    protected void applyTypedItem(boolean aTypedItem) {
        // only for the conditions that offer it
    }

    protected abstract String currentItemId();

    protected abstract void applyItemId(String id);

    @Override
    protected final void buildUI() {
        List<ItemData> items = provideItems();
        itemSelector = new ComboBox<>(label);
        itemSelector.setItems(items);
        itemSelector.setItemLabelGenerator(DescriptionTexts::formatDescription);
        itemSelector.setPlaceholder(placeholder);
        itemSelector.setWidthFull();
        itemSelector.setRequired(true);

        String currentId = currentItemId();
        if (currentId != null) {
            items.stream().filter(i -> i.getId().equals(currentId))
                 .findFirst().ifPresent(itemSelector::setValue);
        }
        itemSelector.addValueChangeListener(e ->
            applyItemId(e.getValue() != null ? e.getValue().getId() : null));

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
            add(typedItemBox, itemSelector);
        } else {
            add(itemSelector);
        }
    }

    @Override
    public final boolean validate() {
        boolean valid = isTyped() || itemSelector.getValue() != null;
        itemSelector.setInvalid(!valid);
        if (!valid) itemSelector.setErrorMessage(errorMessage);
        return valid;
    }

    @Override
    public final String getConditionSummary() {
        if (isTyped()) return VocabularyData.WILDCARD_NOUN;
        if (itemSelector == null || itemSelector.getValue() == null) return "(none)";
        return DescriptionTexts.formatDescription(itemSelector.getValue());
    }

    private boolean isTyped() {
        return typedItemBox != null && typedItemBox.getValue();
    }
}
