package com.pdg.adventure.view.component;

public class VocabularyPickerField extends VocabularyPicker {

    public VocabularyPickerField(String aLabel) {
        super(aLabel);
    }

    public VocabularyPickerField(String label, String tooltip) {
        super(label);
        setTooltipText(tooltip);
    }
}
