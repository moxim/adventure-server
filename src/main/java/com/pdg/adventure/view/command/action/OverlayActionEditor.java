package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.data.value.ValueChangeMode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.action.OverlayActionData;
import com.pdg.adventure.view.support.PictureGrid;

public class OverlayActionEditor extends ActionEditorComponent<OverlayActionData> {

    private static final int MIN_VALUE = 0;
    private static final int MAX_CELL = PictureGrid.SIZE - 1;
    private static final String COLUMN = "column";
    private static final String ROW = "row";
    private static final String WIDTH = "width";
    private static final String HEIGHT = "height";

    private final OverlayActionData overlayActionData;
    private final AdventureData adventureData;
    private IntegerField xField;
    private IntegerField yField;
    private IntegerField widthField;
    private IntegerField heightField;
    private ComboBox<PictureData> pictureComboBox;

    public OverlayActionEditor(OverlayActionData actionData, AdventureData adventureData) {
        super(actionData);
        this.overlayActionData = actionData;
        this.adventureData = adventureData;
    }

    @Override
    protected void buildUI() {
        H4 title = new H4("Overlay Action");
        // TODO: Review needed — the overlay is stretched to its area and goes when the picture on show changes.
        // TODO: Review needed — a width or height of 0 is accepted, although such an overlay shows nothing.
        Span description = new Span("Lay a picture over an area of the picture on show, e.g. an open door over the "
                                    + "closed one. The picture is stretched to the area and stays until the picture "
                                    + "changes. Does nothing if no picture is showing, or if the width or height is 0.");
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        String grid = " of the " + PictureGrid.SIZE + " x " + PictureGrid.SIZE + " grid over the picture";
        xField = numberField("X (column, 0–" + MAX_CELL + ")", MAX_CELL,
                             "The column" + grid + " where the area starts, counted from the left, as on the world map.",
                             overlayActionData.getX());
        yField = numberField("Y (row, 0–" + MAX_CELL + ")", MAX_CELL,
                             "The row" + grid + " where the area starts, counted from the top, as on the world map.",
                             overlayActionData.getY());
        widthField = numberField("Width (cells)", PictureGrid.SIZE,
                                 "How many cells" + grid + " the area spans to the right.",
                                 overlayActionData.getWidth());
        heightField = numberField("Height (cells)", PictureGrid.SIZE,
                                  "How many cells" + grid + " the area spans downwards.",
                                  overlayActionData.getHeight());
        limitSize(widthField, xField.getValue(), COLUMN);
        limitSize(heightField, yField.getValue(), ROW);

        xField.addValueChangeListener(e -> {
            overlayActionData.setX(e.getValue());
            limitSize(widthField, e.getValue(), COLUMN);
            recheck(widthField, WIDTH);
        });
        yField.addValueChangeListener(e -> {
            overlayActionData.setY(e.getValue());
            limitSize(heightField, e.getValue(), ROW);
            recheck(heightField, HEIGHT);
        });
        onChange(widthField, WIDTH, overlayActionData::setWidth);
        onChange(heightField, HEIGHT, overlayActionData::setHeight);

        List<PictureData> pictures = new ArrayList<>(adventureData.getPictureData().values());
        pictures.sort(Comparator.comparing(PictureData::getName, String.CASE_INSENSITIVE_ORDER));

        pictureComboBox = new ComboBox<>("Overlay picture");
        pictureComboBox.setItems(pictures);
        pictureComboBox.setItemLabelGenerator(PictureData::getName);
        pictureComboBox.setPlaceholder("Select a picture");
        pictureComboBox.setWidthFull();
        pictureComboBox.setRequired(true);
        if (overlayActionData.getPictureId() != null) {
            pictures.stream()
                    .filter(picture -> picture.getId().equals(overlayActionData.getPictureId()))
                    .findFirst()
                    .ifPresent(pictureComboBox::setValue);
        }
        pictureComboBox.addValueChangeListener(e -> overlayActionData.setPictureId(
                e.getValue() == null ? null : e.getValue().getId()));

        add(title, description, xField, yField, widthField, heightField, pictureComboBox);
    }

    private static IntegerField numberField(String aLabel, int aMax, String aTooltip, Integer aValue) {
        IntegerField field = new IntegerField(aLabel);
        field.setMin(MIN_VALUE);
        field.setMax(aMax);
        field.setWidthFull();
        field.setRequired(true);
        field.setTooltipText(aTooltip);
        field.setValueChangeMode(ValueChangeMode.EAGER);
        if (aValue != null) {
            field.setValue(aValue);
        }
        return field;
    }

    /** The area must not reach off the grid: the further it starts, the smaller its largest width or height. */
    private static void limitSize(IntegerField aSizeField, Integer aStart, String aStartName) {
        boolean onTheGrid = aStart != null && aStart >= MIN_VALUE && aStart <= MAX_CELL;
        int max = onTheGrid ? PictureGrid.SIZE - aStart : PictureGrid.SIZE;
        aSizeField.setMax(max);
        aSizeField.setHelperText(onTheGrid ? "At most " + max + " from " + aStartName + " " + aStart : null);
    }

    private static void onChange(IntegerField aSizeField, String aName, Consumer<Integer> aSetter) {
        aSizeField.addValueChangeListener(e -> {
            aSetter.accept(e.getValue());
            recheck(aSizeField, aName);
        });
    }

    /** Flags a number that does not fit as soon as it is entered; an empty field is only flagged on saving. */
    private static void recheck(IntegerField aField, String aName) {
        if (aField.getValue() != null) {
            validateNumber(aField, aName);
        }
    }

    @Override
    public boolean validate() {
        boolean xValid = validateNumber(xField, COLUMN);
        boolean yValid = validateNumber(yField, ROW);
        boolean widthValid = validateNumber(widthField, WIDTH);
        boolean heightValid = validateNumber(heightField, HEIGHT);
        boolean pictureValid = pictureComboBox.getValue() != null;
        pictureComboBox.setInvalid(!pictureValid);
        if (!pictureValid) {
            pictureComboBox.setErrorMessage("Please select a picture");
        }
        return xValid && yValid && widthValid && heightValid && pictureValid;
    }

    private static boolean validateNumber(IntegerField aField, String aName) {
        Integer value = aField.getValue();
        boolean valid = value != null && value >= MIN_VALUE && value <= aField.getMax();
        aField.setInvalid(!valid);
        if (!valid) {
            aField.setErrorMessage(
                    "Please enter a " + aName + " between " + MIN_VALUE + " and " + aField.getMax());
        }
        return valid;
    }

    @Override
    public String getActionSummary() {
        PictureData selected = pictureComboBox == null ? null : pictureComboBox.getValue();
        if (selected == null || xField.getValue() == null || yField.getValue() == null
            || widthField.getValue() == null || heightField.getValue() == null) {
            return "(none)";
        }
        return xField.getValue() + ", " + yField.getValue() + ", " + widthField.getValue() + " x "
               + heightField.getValue() + " " + selected.getName();
    }
}
