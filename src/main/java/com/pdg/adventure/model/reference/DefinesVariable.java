package com.pdg.adventure.model.reference;

/** An action that gives a variable a value, so the variable exists with a start value. */
public interface DefinesVariable {
    String getVariableName();

    int startValue();
}
