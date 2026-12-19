package com.pdg.adventure.view.sound;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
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
import com.pdg.adventure.model.SoundData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.SoundService;
import com.pdg.adventure.view.adventure.AdventureEditorView;
import com.pdg.adventure.view.component.EntityList;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;

/** The list of an adventure's sounds, with a play button per sound; modelled on the picture menu. */
@Route(value = "author/adventures/:adventureId/sounds", layout = SoundsMainLayout.class)
@PageTitle("Sounds")
@RolesAllowed("ROLE_AUTHOR")
public class SoundMenuView extends VerticalLayout implements BeforeEnterObserver {

    private static final long KIBIBYTE = 1024L;
    private static final long MEBIBYTE = KIBIBYTE * KIBIBYTE;

    private final transient SoundService soundService;
    private final transient AdventureService adventureService;
    private final transient AdventureAccessService accessService;

    private final EntityList<SoundData> list;
    private final Span numberOfSounds;

    private transient AdventureData adventureData;

    public SoundMenuView(SoundService aSoundService, AdventureService anAdventureService,
                         AdventureAccessService anAccessService) {
        setSizeFull();

        soundService = aSoundService;
        adventureService = anAdventureService;
        accessService = anAccessService;

        numberOfSounds = new Span();

        list = new EntityList<>(buildGrid(), "Find sound", "Find sounds by name",
                                (sound, term) -> sound.getName().toLowerCase(Locale.ROOT).contains(term));
        list.onOpen("Edit", this::navigateToSoundEditor);
        list.usages("sound", SoundData::getName,
                    sound -> SoundUsageTracker.findSoundUsages(adventureData, sound.getId()));
        list.onDelete(this::delete);

        Button edit = new Button("Edit Sound", _ -> list.selected().ifPresent(this::navigateToSoundEditor));
        list.enableWithSelection(edit);

        Button create = new Button("Create Sound", _ -> UI.getCurrent().navigate(SoundEditorView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));

        Button backButton = new Button("Back", _ -> HistoryNavigation.navigateUp(AdventureEditorView.class,
                new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));
        backButton.addClickShortcut(Key.ESCAPE);

        VerticalLayout leftSide = new VerticalLayout(numberOfSounds, edit, create, backButton);
        leftSide.setMaxWidth("25%");
        leftSide.setMinWidth("25%");
        leftSide.setWidth("25%");

        Span hint = new Span("Sounds must be mp3 files, at most 6MB. "
                             + "Double-click a sound to edit it, or right-click for more options.");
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
        numberOfSounds.setText("Sounds: " + adventureData.getSoundData().size());
        list.setItems(adventureData.getSoundData().values());
    }

    private Grid<SoundData> buildGrid() {
        Grid<SoundData> grid = new Grid<>(SoundData.class, false);
        grid.addColumn(new ComponentRenderer<>(this::playButtonFor)).setHeader("Play").setAutoWidth(true)
            .setFlexGrow(0);
        grid.addColumn(SoundData::getName).setHeader("Name").setSortable(true).setAutoWidth(true);
        grid.addColumn(sound -> formatSize(sound.getSizeBytes())).setHeader("Size").setAutoWidth(true);
        grid.addColumn(sound -> SoundUsageTracker.countSoundUsages(adventureData, sound.getId()))
            .setHeader("Used").setAutoWidth(true);
        grid.setSizeFull();
        grid.setEmptyStateText("No sounds found. Upload some to bring your adventure to life.");
        return grid;
    }

    /** The audio bytes are fetched only when the button is used: the content reference is lazy. */
    private SoundPlayButton playButtonFor(SoundData aSound) {
        return new SoundPlayButton(aSound::audioBytes);
    }

    /** 2048 bytes read as "2.0 KB"; sounds are at most 6 MiB. */
    static String formatSize(long aSizeBytes) {
        if (aSizeBytes >= MEBIBYTE) {
            return String.format(Locale.ROOT, "%.1f MB", aSizeBytes / (double) MEBIBYTE);
        }
        if (aSizeBytes >= KIBIBYTE) {
            return String.format(Locale.ROOT, "%.1f KB", aSizeBytes / (double) KIBIBYTE);
        }
        return aSizeBytes + " B";
    }

    private void navigateToSoundEditor(SoundData aSound) {
        UI.getCurrent().navigate(SoundEditorView.class,
                                 new RouteParameters(new RouteParam(RouteIds.SOUND_ID.getValue(), aSound.getId()),
                                                     new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                    adventureData.getId())));
    }

    /** The adventure is saved before the audio goes, so it never points at a missing sound. */
    private void delete(SoundData aSound) {
        String soundId = aSound.getId();
        adventureData.getSoundData().remove(soundId);
        adventureService.saveAdventureData(adventureData);
        soundService.delete(soundId);
        fillGUI();
    }

    EntityList<SoundData> list() {
        return list;
    }
}
