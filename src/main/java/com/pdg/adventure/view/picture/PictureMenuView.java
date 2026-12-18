package com.pdg.adventure.view.picture;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParam;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.theme.lumo.LumoUtility;

import jakarta.annotation.security.RolesAllowed;

import java.util.Locale;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.PictureService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.component.EntityList;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

@Route(value = "author/adventures/:adventureId/pictures", layout = PicturesMainLayout.class)
@PageTitle("Pictures")
@RolesAllowed("ROLE_AUTHOR")
public class PictureMenuView extends VerticalLayout implements BeforeEnterObserver {

    private final transient AdventureService adventureService;
    private final transient PictureService pictureService;
    private final transient AdventureAccessService accessService;

    private final EntityList<PictureData> list;
    private final Span numberOfPictures;

    private transient AdventureData adventureData;

    public PictureMenuView(AdventureService anAdventureService, PictureService aPictureService,
                           AdventureAccessService anAccessService) {
        setSizeFull();

        adventureService = anAdventureService;
        pictureService = aPictureService;
        accessService = anAccessService;

        numberOfPictures = new Span();

        list = new EntityList<>(buildGrid(), "Find picture", "Find pictures by name",
                                (picture, term) -> picture.getName().toLowerCase(Locale.ROOT).contains(term));
        list.onOpen("Edit", this::navigateToPictureEditor);
        list.usages("picture", PictureData::getName,
                    picture -> PictureUsageTracker.findPictureUsages(adventureData, picture.getId()));
        list.onDelete(this::delete);

        Button edit = new Button("Edit Picture", _ -> list.selected().ifPresent(this::navigateToPictureEditor));
        list.enableWithSelection(edit);

        Button create = new Button("Create Picture", _ -> UI.getCurrent().navigate(PictureEditorView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));

        Button backButton = new Button("Back", _ -> HistoryNavigation.navigateUp(AdventureEditorView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(numberOfPictures, edit, create, backButton);
        leftSide.setMaxWidth("25%");
        leftSide.setMinWidth("25%");
        leftSide.setWidth("25%");

        Span hint = new Span("Pictures can be any JPG, PNG or WebP image, but must be smaller than 2MB. " +
                             "You can double-click a picture to edit it, or right-click for more options.");
        hint.addClassNames(LumoUtility.TextColor.SECONDARY, LumoUtility.FontSize.SMALL);

        VerticalLayout rightSide = new VerticalLayout(hint, list.searchField(), list.grid());
        rightSide.setSizeFull();

        HorizontalLayout mainRow = new HorizontalLayout(leftSide, rightSide);
        mainRow.setSizeFull();

        setMargin(true);
        setPadding(true);

        add(mainRow);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure =
                AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        adventureData = resolvedAdventure.get();
        fillGUI();
    }

    private void fillGUI() {
        numberOfPictures.setText("Pictures: " + adventureData.getPictureData().size());
        list.setItems(adventureData.getPictureData().values());
    }

    private Grid<PictureData> buildGrid() {
        Grid<PictureData> grid = new Grid<>(PictureData.class, false);
        grid.addColumn(new ComponentRenderer<>(this::thumbnailFor)).setHeader("Preview").setAutoWidth(true)
            .setFlexGrow(0);
        grid.addColumn(PictureData::getName).setHeader("Name").setSortable(true).setAutoWidth(true);
        grid.addColumn(picture -> PictureUsageTracker.countPictureUsages(adventureData, picture.getId()))
            .setHeader("Used").setAutoWidth(true);
        grid.setSizeFull();
        grid.setEmptyStateText("No pictures found. Upload some to bring locations to life.");
        return grid;
    }

    private Image thumbnailFor(PictureData picture) {
        Image thumbnail = new Image();
        thumbnail.setMaxHeight("48px");
        thumbnail.setSrc(event -> {
            event.inline();
            event.setContentType(picture.getContentType());
            event.getOutputStream().write(picture.imageBytes());
        });
        return thumbnail;
    }

    private void navigateToPictureEditor(PictureData aPicture) {
        UI.getCurrent().navigate(PictureEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.PICTURE_ID.getValue(), aPicture.getId()),
                                                     new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())));
    }

    /** The adventure is saved before the image goes, so it never points at a missing picture. */
    private void delete(PictureData aPicture) {
        String pictureId = aPicture.getId();
        adventureData.getPictureData().remove(pictureId);
        adventureService.saveAdventureData(adventureData);
        pictureService.delete(pictureId);
        fillGUI();
    }

    EntityList<PictureData> list() {
        return list;
    }
}
