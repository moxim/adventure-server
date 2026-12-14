package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** A click on the picture in the cell x (column), y (row) of the 20 x 20 grid, both counted from 0. */
@TypeAlias("condition.Clicked")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ClickedConditionData extends PreConditionData {
    private Integer x;
    private Integer y;
}
