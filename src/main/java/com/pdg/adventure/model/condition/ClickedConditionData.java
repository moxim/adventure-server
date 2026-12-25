package com.pdg.adventure.model.condition;

import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * A click on the picture in an area of the 20 x 20 grid: from the cell x0 (column), y0 (row) to the cell x1, y1, both
 * included and all counted from 0. A single cell has the same cell at both corners; that is also what a condition
 * stored without x1 and y1 means, from when it named one cell only. For the same reason the first corner is stored
 * under the names x and y.
 */
@TypeAlias("condition.Clicked")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ClickedConditionData extends PreConditionData {
    @Field("x")
    private Integer x0;
    @Field("y")
    private Integer y0;
    private Integer x1;
    private Integer y1;

    /** The last column; the first one if none is stored. */
    public Integer getX1() {
        return x1 == null ? x0 : x1;
    }

    /** The last row; the first one if none is stored. */
    public Integer getY1() {
        return y1 == null ? y0 : y1;
    }
}
