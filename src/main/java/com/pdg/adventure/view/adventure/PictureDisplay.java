package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.dom.DomEvent;
import com.vaadin.flow.server.streams.DownloadHandler;
import tools.jackson.databind.JsonNode;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.PictureOverlayData;
import com.pdg.adventure.view.support.PictureGrid;

/**
 * The picture of the play screen with the overlays laid over it, and where a click on it lands. It knows pictures,
 * not the game: the run view tells it what to show and decides what a clicked cell means.
 */
class PictureDisplay extends Div {

    /** A click landed on the drawn picture, in this cell (each 0 to {@code PictureGrid.SIZE - 1}). */
    interface CellListener extends Serializable {
        void clicked(int aColumn, int aRow);
    }

    private static final String POSITION = "position";
    private static final String OFFSET_X = "event.offsetX";
    private static final String OFFSET_Y = "event.offsetY";
    private static final String BOX_WIDTH = "element.clientWidth";
    private static final String BOX_HEIGHT = "element.clientHeight";
    private static final String NATURAL_WIDTH = "element.naturalWidth";
    private static final String NATURAL_HEIGHT = "element.naturalHeight";
    /**
     * Runs on the picture ({@code this}): lays the overlay layer ($0) exactly over the drawn picture, the way
     * {@code object-fit: contain} draws it (scaled to fit the box, centred), and keeps it there when the picture loads
     * or the box resizes. The same maths as {@code PictureGrid#cellAt}, so a cell on screen is the cell a click reports.
     */
    private static final String FIT_OVERLAY_LAYER = """
            const img = this, layer = $0;
            const fit = () => {
              if (!img.naturalWidth || !img.naturalHeight) { return; }
              const scale = Math.min(img.clientWidth / img.naturalWidth, img.clientHeight / img.naturalHeight);
              const width = img.naturalWidth * scale, height = img.naturalHeight * scale;
              layer.style.left = (img.offsetLeft + (img.clientWidth - width) / 2) + 'px';
              layer.style.top = (img.offsetTop + (img.clientHeight - height) / 2) + 'px';
              layer.style.width = width + 'px';
              layer.style.height = height + 'px';
            };
            if (img._overlayFit) {
              img.removeEventListener('load', img._overlayFit);
              img._overlayObserver.disconnect();
            }
            img._overlayFit = fit;
            img._overlayObserver = new ResizeObserver(fit);
            img._overlayObserver.observe(img);
            img.addEventListener('load', fit);
            fit();
            """;

    private final CellListener listener;
    private final Image picture = new Image();
    // Holds the overlay pictures; JS (see FIT_OVERLAY_LAYER) keeps it exactly over the drawn picture, letterbox excluded.
    private final Div overlayLayer = new Div();
    private String displayedPictureId;
    private transient List<PictureOverlayData> displayedOverlays = List.of();

    PictureDisplay(CellListener aListener) {
        listener = aListener;
        add(picture, overlayLayer);

        setWidthFull();
        getStyle().set("flex", "0 0 auto");
        setVisible(false);
        getStyle().set(POSITION, "relative");
        // pointer-events: none lets a click on an overlay reach the picture below it, so a CLICKED condition still fires.
        overlayLayer.getStyle().set(POSITION, "absolute").set("pointer-events", "none");
        picture.addAttachListener(_ -> picture.getElement().executeJs(FIT_OVERLAY_LAYER, overlayLayer));
        picture.getStyle().set("max-width", "1280px");
        // Also at most half the window: a wide window need not be a tall one, and the text below must stay readable.
        picture.getStyle().set("max-height", "min(720px, 50vh)");
        picture.getStyle().set("width", "100%");
        picture.getStyle().set("height", "auto");
        picture.getStyle().set("object-fit", "contain");
        picture.getStyle().set("display", "block");
        picture.getStyle().set("margin", "0 auto");
        // A click on the picture is an input stream of its own: the browser reports where it landed and how big the
        // box and the picture are, and PictureGrid works out the cell (the picture may be letterboxed inside its box).
        picture.getElement().addEventListener("click", this::onClick)
               .addEventData(OFFSET_X).addEventData(OFFSET_Y)
               .addEventData(BOX_WIDTH).addEventData(BOX_HEIGHT)
               .addEventData(NATURAL_WIDTH).addEventData(NATURAL_HEIGHT);
    }

    /**
     * Shows the picture with its overlays; hidden if the picture is not among the given ones. When neither the
     * picture nor the overlays changed it does nothing, so the browser does not load the picture again.
     */
    void show(String aPictureIdOrNull, List<PictureOverlayData> someOverlays, Map<String, PictureData> somePictures) {
        if (Objects.equals(aPictureIdOrNull, displayedPictureId) && someOverlays.equals(displayedOverlays)) {
            return;
        }
        boolean pictureChanged = !Objects.equals(aPictureIdOrNull, displayedPictureId);
        displayedPictureId = aPictureIdOrNull;
        displayedOverlays = someOverlays;

        PictureData shown = aPictureIdOrNull == null ? null : somePictures.get(aPictureIdOrNull);
        if (shown == null) {
            overlayLayer.removeAll();
            setVisible(false);
            return;
        }
        if (pictureChanged) {
            picture.setSrc(streamOf(shown));
        }
        showOverlays(someOverlays, somePictures);
        setVisible(true);
    }

    /** Shows by the mouse pointer, a hand, whether a click on the picture counts. */
    void setClickable(boolean isClickable) {
        picture.getStyle().set("cursor", isClickable ? "pointer" : null);
    }

    /** Hides the display and forgets what it showed, so the next {@link #show} draws afresh. */
    void clear() {
        displayedPictureId = null;
        displayedOverlays = List.of();
        overlayLayer.removeAll();
        setVisible(false);
    }

    /**
     * A click on the picture: the offsets are measured from the top-left corner of the box that shows the picture,
     * the natural size is the picture's own. Only a click inside the drawn picture is reported, not one in the
     * margin of a letterboxed picture.
     */
    void clickAt(double anOffsetX, double anOffsetY, double aBoxWidth, double aBoxHeight,
                 double aNaturalWidth, double aNaturalHeight) {
        PictureGrid.cellAt(anOffsetX, anOffsetY, aBoxWidth, aBoxHeight, aNaturalWidth, aNaturalHeight)
                   .ifPresent(cell -> listener.clicked(cell.column(), cell.row()));
    }

    private void onClick(DomEvent anEvent) {
        JsonNode data = anEvent.getEventData();
        clickAt(data.get(OFFSET_X).asDouble(), data.get(OFFSET_Y).asDouble(),
                data.get(BOX_WIDTH).asDouble(), data.get(BOX_HEIGHT).asDouble(),
                data.get(NATURAL_WIDTH).asDouble(), data.get(NATURAL_HEIGHT).asDouble());
    }

    /** Rebuilds the overlay images: each fills the area it names in cells, as percentages of the layer. */
    private void showOverlays(List<PictureOverlayData> someOverlays, Map<String, PictureData> somePictures) {
        overlayLayer.removeAll();
        for (PictureOverlayData overlay : someOverlays) {
            PictureData overlayPicture = somePictures.get(overlay.getPictureId());
            if (overlayPicture == null) {
                continue;
            }
            Image image = new Image();
            image.setSrc(streamOf(overlayPicture));
            double cell = 100.0 / PictureGrid.SIZE;
            image.getStyle().set(POSITION, "absolute")
                 .set("left", overlay.getColumn() * cell + "%").set("top", overlay.getRow() * cell + "%")
                 .set("width", overlay.getWidth() * cell + "%").set("height", overlay.getHeight() * cell + "%")
                 // TODO: Review needed — the overlay is stretched to its area, whatever its own proportions.
                 .set("object-fit", "fill");
            overlayLayer.add(image);
        }
    }

    private static DownloadHandler streamOf(PictureData aPicture) {
        return event -> {
            event.inline();
            event.setContentType(aPicture.getContentType());
            event.getOutputStream().write(aPicture.imageBytes());
        };
    }
}
