package com.pdg.adventure.view.adventure;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Image;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.model.PictureOverlayData;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.support.PictureGrid;

class PictureDisplayTest extends BrowserlessTest {

    private static final double CELL_PERCENT = 100.0 / PictureGrid.SIZE;

    private final List<int[]> clicks = new ArrayList<>();
    private final Map<String, PictureData> pictures = new HashMap<>();
    private PictureDisplay display;

    @BeforeEach
    void setUp() {
        pictures.put("room", picture("room"));
        pictures.put("door", picture("door"));
        display = new PictureDisplay((column, row) -> clicks.add(new int[] {column, row}));
        UI.getCurrent().add(display);
    }

    @Test
    void anUnknownPicture_hidesTheDisplay() {
        display.show("room", List.of(), pictures);
        assertThat(display.isVisible()).isTrue();

        display.show("gone", List.of(), pictures);

        assertThat(display.isVisible()).isFalse();
        assertThat(find(Image.class, display).exists()).isFalse();
    }

    @Test
    void overlaysFillTheirCells() {
        display.show("room", List.of(new PictureOverlayData(2, 3, 2, 1, "door")), pictures);

        List<Image> images = find(Image.class, display).all();
        assertThat(images).hasSize(2);
        Image overlay = images.get(1);
        assertThat(overlay.getStyle().get("left")).isEqualTo(2 * CELL_PERCENT + "%");
        assertThat(overlay.getStyle().get("top")).isEqualTo(3 * CELL_PERCENT + "%");
        assertThat(overlay.getStyle().get("width")).isEqualTo(2 * CELL_PERCENT + "%");
        assertThat(overlay.getStyle().get("height")).isEqualTo(1 * CELL_PERCENT + "%");
        assertThat(overlay.getParent().orElseThrow().getStyle().get("pointer-events")).isEqualTo("none");
    }

    @Test
    void anOverlayWithoutItsPicture_isSkipped() {
        display.show("room", List.of(new PictureOverlayData(0, 0, 1, 1, "gone"),
                                     new PictureOverlayData(1, 1, 1, 1, "door")), pictures);

        assertThat(find(Image.class, display).all()).hasSize(2);
    }

    @Test
    void theSamePictureAgain_changesNothing() {
        List<PictureOverlayData> overlays = List.of(new PictureOverlayData(1, 1, 1, 1, "door"));
        display.show("room", overlays, pictures);
        Image picture = find(Image.class, display).all().getFirst();
        Image overlay = find(Image.class, display).all().get(1);
        String source = picture.getElement().getAttribute("src");

        display.show("room", List.copyOf(overlays), pictures);

        List<Image> images = find(Image.class, display).all();
        assertThat(images.getFirst()).isSameAs(picture);
        assertThat(images.getFirst().getElement().getAttribute("src")).isEqualTo(source);
        assertThat(images.get(1)).as("the overlays are not rebuilt").isSameAs(overlay);
    }

    @Test
    void aClickInTheMargin_isNotReported() {
        // A square picture in a 1000 x 500 box is drawn 500 wide, from x = 250 to 750.
        display.clickAt(100, 250, 1000, 500, 500, 500);
        assertThat(clicks).isEmpty();

        display.clickAt(500, 250, 1000, 500, 500, 500);
        assertThat(clicks).hasSize(1);
        assertThat(clicks.getFirst()).containsExactly(PictureGrid.SIZE / 2, PictureGrid.SIZE / 2);
    }

    @Test
    void clear_showsTheNextPictureAfresh() {
        display.show("room", List.of(new PictureOverlayData(1, 1, 1, 1, "door")), pictures);

        display.clear();
        assertThat(display.isVisible()).isFalse();

        display.show("room", List.of(), pictures);
        assertThat(display.isVisible()).isTrue();
        assertThat(find(Image.class, display).all()).as("the old overlay is gone").hasSize(1);
    }

    private static PictureData picture(String anId) {
        PictureData picture = new PictureData();
        picture.setId(anId);
        picture.setContentType("image/png");
        picture.setPictureContent(TestSupporter.pictureContent("content-" + anId, new byte[] {1, 2, 3}));
        return picture;
    }
}
