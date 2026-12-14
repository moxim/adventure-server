package com.pdg.adventure.view.command.condition;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.condition.CarriedConditionData;

@AutoRegisterConditionEditor
public class CarriedConditionEditor extends AbstractSingleItemConditionEditor<CarriedConditionData> {

    public CarriedConditionEditor(CarriedConditionData conditionData, AdventureData adventureData) {
        super(conditionData, adventureData, "Item", "Select item", "Please select an item");
    }

    @Override
    protected boolean offersTypedItem() { return true; }

    @Override
    protected boolean currentTypedItem() { return typedCondition.isTypedItem(); }

    @Override
    protected void applyTypedItem(boolean aTypedItem) {
        typedCondition.setTypedItem(aTypedItem);
        if (aTypedItem) {
            typedCondition.setThingId(null);
        }
    }

    @Override
    protected String currentItemId() { return typedCondition.getThingId(); }

    @Override
    protected void applyItemId(String id) { typedCondition.setThingId(id); }
}
