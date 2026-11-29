package com.pdg.adventure.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A picture laid over an area of the picture on show, as the Overlay action does: it starts at the cell (column, row;
 * each 0 to 19) and spans width cells to the right and height cells down.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PictureOverlayData {
    private int column;
    private int row;
    private int width;
    private int height;
    private String pictureId;
}
