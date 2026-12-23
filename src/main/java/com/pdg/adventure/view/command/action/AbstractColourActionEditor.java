package com.pdg.adventure.view.command.action;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.GameColour;
import com.pdg.adventure.model.action.ActionData;

/**
 * Base of the editors for the actions that set a colour (Ink, Paper): a field that takes a name, a hex value or
 * Default, a swatch that opens the browser's own colour chooser, and a preview.
 */
abstract class AbstractColourActionEditor<D extends ActionData> extends ActionEditorComponent<D> {
    static final String SAMPLE_TEXT = "You are in the great hall.";
    private static final String DEFAULT_LABEL = "Default";
    private static final String ERROR = "Pick a colour or enter one like #1A2B3C";

    private ComboBox<String> field;
    private Input swatch;

    AbstractColourActionEditor(D actionData) {
        super(actionData);
    }

    abstract String title();

    abstract String descriptionText();

    abstract String storedColour();

    abstract void setStoredColour(String aColour);

    /** The preview, and whatever else belongs below the field. */
    abstract List<Component> preview();

    /** Shows the colour in the preview; null for Default or no colour. */
    abstract void updatePreview(GameColour aColour);

    @Override
    protected void buildUI() {
        H4 title = new H4(title());
        Span description = new Span(descriptionText());
        description.getStyle().set("color", "var(--lumo-secondary-text-color)");

        List<String> labels = new ArrayList<>(List.of(DEFAULT_LABEL));
        GameColour.named().forEach(colour -> labels.add(colour.label()));
        field = new ComboBox<>("Colour");
        field.setItems(labels);
        field.setPlaceholder("A name or #1A2B3C");
        field.setRequired(true);
        field.setManualValidation(true);
        field.setAllowCustomValue(true);
        field.addCustomValueSetListener(event -> enterColour(event.getDetail()));

        swatch = new Input();
        swatch.setType("color");
        swatch.getElement().setAttribute("title", "Choose a colour");
        swatch.setAriaLabel("Choose a colour");
        swatch.getStyle().set("width", "3em").set("height", "var(--lumo-size-m)");

        HorizontalLayout row = new HorizontalLayout(field, swatch);
        row.setWidthFull();
        row.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.BASELINE);
        row.expand(field);

        add(title, description, row);
        preview().forEach(this::add);

        if (storedColour() != null) {
            field.setValue(labelOf(storedColour()));
        }
        showColour();
        field.addValueChangeListener(event -> {
            setStoredColour(storedFormOf(event.getValue()));
            field.setInvalid(false);
            showColour();
        });
        swatch.addValueChangeListener(event -> enterColour(event.getValue()));
    }

    /** Takes what the author typed or chose in the swatch; anything that is no colour leaves the action without one. */
    void enterColour(String aText) {
        String stored = storedFormOf(aText);
        if (stored == null) {
            field.clear();
            showError();
        } else {
            field.setValue(labelOf(stored));
        }
    }

    private void showError() {
        field.setErrorMessage(ERROR);
        field.setInvalid(true);
    }

    private void showColour() {
        Optional<GameColour> colour = GameColour.parse(storedColour());
        // Setting the swatch comes back through enterColour with the colour the field already has. It cannot show
        // Default, so it then keeps the last colour.
        colour.ifPresent(shown -> swatch.setValue(shown.hex()));
        updatePreview(colour.orElse(null));
    }

    private static String storedFormOf(String aText) {
        if (aText != null && DEFAULT_LABEL.equalsIgnoreCase(aText.trim())) {
            return GameColour.DEFAULT;
        }
        return GameColour.parse(aText).map(GameColour::hex).orElse(null);
    }

    private static String labelOf(String aStoredColour) {
        return GameColour.DEFAULT.equals(aStoredColour)
               ? DEFAULT_LABEL
               : GameColour.parse(aStoredColour).map(GameColour::label).orElse(null);
    }

    /** A line of game text for the preview. */
    static Span sample() {
        Span sample = new Span(SAMPLE_TEXT);
        sample.getStyle().set("display", "block")
              .set("padding", "var(--lumo-space-s) var(--lumo-space-m)")
              .set("border", "1px solid var(--lumo-contrast-20pct)");
        return sample;
    }

    @Override
    public boolean validate() {
        boolean valid = field.getValue() != null;
        if (valid) {
            field.setInvalid(false);
        } else {
            showError();
        }
        return valid;
    }

    @Override
    public String getActionSummary() {
        return field == null || field.getValue() == null ? "(none)" : field.getValue();
    }
}
