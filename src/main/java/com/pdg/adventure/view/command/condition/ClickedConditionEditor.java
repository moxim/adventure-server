package com.pdg.adventure.view.command.condition;

import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.pdg.adventure.model.condition.ClickedConditionData;
import com.pdg.adventure.view.support.PictureGrid;

public class ClickedConditionEditor extends ConditionEditorComponent<ClickedConditionData> {

    private static final int MIN_CELL = 0;
    private static final int MAX_CELL = PictureGrid.SIZE - 1;
    private static final String RANGE = ", " + MIN_CELL + "–" + MAX_CELL + ")";
    private static final String FROM_THE_LEFT = "Counted from the left, as on the world map.";
    private static final String FROM_THE_TOP = "Counted from the top, as on the world map.";

    private final ClickedConditionData typedCondition;
    private IntegerField x0Field;
    private IntegerField y0Field;
    private IntegerField x1Field;
    private IntegerField y1Field;

    public ClickedConditionEditor(ClickedConditionData conditionData) {
        super(conditionData);
        this.typedCondition = conditionData;
    }

    @Override
    protected void buildUI() {
        // A condition stored as a single cell has no second corner of its own: give it one, or it would follow the
        // first corner when the author changes that, while the field still shows the old number.
        typedCondition.setX1(typedCondition.getX1());
        typedCondition.setY1(typedCondition.getY1());

        x0Field = cellField("X0 (first column" + RANGE, FROM_THE_LEFT, typedCondition.getX0(), typedCondition::setX0);
        y0Field = cellField("Y0 (first row" + RANGE, FROM_THE_TOP, typedCondition.getY0(), typedCondition::setY0);
        x1Field = cellField("X1 (last column" + RANGE, FROM_THE_LEFT, typedCondition.getX1(), typedCondition::setX1);
        y1Field = cellField("Y1 (last row" + RANGE, FROM_THE_TOP, typedCondition.getY1(), typedCondition::setY1);

        add(x0Field, y0Field, x1Field, y1Field);
    }

    private static IntegerField cellField(String aLabel, String aTooltip, Integer aValue, Consumer<Integer> aSetter) {
        IntegerField field = new IntegerField(aLabel);
        field.setMin(MIN_CELL);
        field.setMax(MAX_CELL);
        field.setWidthFull();
        field.setRequired(true);
        field.setTooltipText("Succeeds when the player clicked in the area from X0, Y0 to X1, Y1 (both included) of the "
                             + PictureGrid.SIZE + " x " + PictureGrid.SIZE + " grid over the picture. For a single "
                             + "cell, X1 is X0 and Y1 is Y0. " + aTooltip);
        field.setValueChangeMode(ValueChangeMode.EAGER);
        if (aValue != null) {
            field.setValue(aValue);
        }
        field.addValueChangeListener(e -> aSetter.accept(e.getValue()));
        return field;
    }

    @Override
    public boolean validate() {
        boolean x0Valid = validateCell(x0Field, "first column", MIN_CELL);
        boolean y0Valid = validateCell(y0Field, "first row", MIN_CELL);
        boolean x1Valid = validateCell(x1Field, "last column", x0Valid ? x0Field.getValue() : MIN_CELL);
        boolean y1Valid = validateCell(y1Field, "last row", y0Valid ? y0Field.getValue() : MIN_CELL);
        return x0Valid && y0Valid && x1Valid && y1Valid;
    }

    private static boolean validateCell(IntegerField aField, String aName, int aMin) {
        Integer value = aField.getValue();
        boolean valid = value != null && value >= aMin && value <= MAX_CELL;
        aField.setInvalid(!valid);
        if (!valid) {
            aField.setErrorMessage("Please enter a " + aName + " between " + aMin + " and " + MAX_CELL);
        }
        return valid;
    }

    @Override
    public String getConditionSummary() {
        if (x0Field == null || Stream.of(x0Field, y0Field, x1Field, y1Field).map(IntegerField::getValue)
                                     .anyMatch(Objects::isNull)) {
            return "(none)";
        }
        return "clicked " + x0Field.getValue() + ", " + y0Field.getValue() + ", " + x1Field.getValue() + ", "
               + y1Field.getValue();
    }
}
