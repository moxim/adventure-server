package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/**
 * The picture an OverlayAction lays over an area of the 20 x 20 grid: it starts at the cell x (column), y (row), both
 * counted from 0, and spans width cells to the right and height cells down. Width and height are 1 unless set, which is
 * also what an action stored without them means.
 */
@TypeAlias("action.Overlay")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class OverlayActionData extends ActionData {
    private Integer x;
    private Integer y;
    private Integer width = 1;
    private Integer height = 1;
    private String pictureId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.PICTURE, pictureId));
    }
}
