package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.view.component.AdventureFontSelect;
import com.pdg.adventure.view.component.EditorLifecycle;
import com.pdg.adventure.view.item.AllItemsMenuView;
import com.pdg.adventure.view.location.LocationsMenuView;
import com.pdg.adventure.view.message.MessagesMenuView;
import com.pdg.adventure.view.variable.VariablesMenuView;
import com.pdg.adventure.view.picture.PictureMenuView;
import com.pdg.adventure.view.sound.SoundMenuView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.AdventureContents;
import com.pdg.adventure.view.support.DescriptionTexts;
import com.pdg.adventure.view.support.ViewHints;
import com.pdg.adventure.view.systemmessage.SystemMessagesView;
import com.pdg.adventure.view.vocabulary.VocabularyMenuView;
import com.pdg.adventure.view.workflow.WorkflowOneEditorView;
import com.pdg.adventure.view.workflow.ResponsesEditorView;
import com.pdg.adventure.view.workflow.SubWorkflowsMenuView;
import com.pdg.adventure.view.workflow.WorkflowTwoEditorView;

@Route(value = "author/adventures/:adventureId/edit", layout = AdventuresMainLayout.class)
@RouteAlias(value = "author/adventures/new", layout = AdventuresMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
public class AdventureEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private static final String WORLD_MAP_HELPER = "The picture shown as the map of your world. Upload pictures first.";
    private static final String WORLD_MAP_HELPER_NEW =
            "Save the adventure and upload pictures first, then choose the world map here.";

    private final Button testButton = new Button("Test");
    private final TextField startLocation;
    private final TextField numberOfLocations;
    private final TextField numberOfItems;
    private final TextField numberOfMessages;
    private final TextField numberOfPictures;
    private final TextField numberOfSounds;
    private final ComboBox<PictureData> worldMapSelect;
    private final EditorLifecycle<AdventureData> lifecycle =
            new EditorLifecycle<>(AdventureData.class, "the adventure");
    private final Binder<AdventureData> binder = lifecycle.binder();
    private final transient AdventureAccessService accessService;
    AdventureData adventureData;
    private String pageTitle;
    private boolean isNewAdventure;
    private final List<Button> menuButtons = new ArrayList<>();

    private static final String NUMBER_TEXT_WIDTH = "120px";

    public AdventureEditorView(AdventureAccessService anAccessService) {

        accessService = anAccessService;

        TextField title = getTitleField();
        Select<AdventureFont> fontSelect = getFontSelect();
        worldMapSelect = getWorldMapSelect();
        HorizontalLayout titleStartRow = new HorizontalLayout(title,
                                                              fontSelect,
                                                              worldMapSelect);

        startLocation = getReadOnlyTextField("Start Location");
        startLocation.setHelperText("The location where a player starts in this adventure. Set it in the locations menu.");
        startLocation.setMaxWidth("150px");

        numberOfLocations = getReadOnlyTextField("Total Locations");
        numberOfLocations.setMaxWidth(NUMBER_TEXT_WIDTH);
        numberOfLocations.setHelperText("The number of locations in this adventure.");

        numberOfItems = getReadOnlyTextField("Total Items");
        numberOfItems.setMaxWidth(NUMBER_TEXT_WIDTH);
        numberOfItems.setHelperText("The number of items in this adventure.");

        numberOfMessages = getReadOnlyTextField("Total Messages");
        numberOfMessages.setMaxWidth(NUMBER_TEXT_WIDTH);
        numberOfMessages.setHelperText("The number of messages in this adventure.");

        numberOfPictures = getReadOnlyTextField("Total Pictures");
        numberOfPictures.setMaxWidth(NUMBER_TEXT_WIDTH);
        numberOfPictures.setHelperText("The number of pictures in this adventure.");

        numberOfSounds = getReadOnlyTextField("Total Sounds");
        numberOfSounds.setMaxWidth(NUMBER_TEXT_WIDTH);
        numberOfSounds.setHelperText("The number of sounds in this adventure.");

        VerticalLayout details = createDetails(titleStartRow);

        setMargin(true);
        setPadding(true);

        setUpLifecycle();

        testButton.setEnabled(false);
        testButton.addClickListener(_ -> UI.getCurrent().navigate(AdventureRunView.editorTestPath(
                adventureData.getId())));

        HorizontalLayout hl = new HorizontalLayout(getNaviButtons(), details);

        add(hl);
    }

    private void setUpLifecycle() {
        lifecycle.onBack(() -> new EditorLifecycle.BackTarget(AdventuresMenuView.class, RouteParameters.empty()));
        lifecycle.onSave(this::store);
        lifecycle.onRefresh(() -> {
            checkIfMenusAvailable();
            checkIfTestAvailable();
        });
    }

    private void store(AdventureData anAdventure) {
        if (isNewAdventure) {
            accessService.createAdventure(anAdventure, ViewHints.getCurrentUser());
            isNewAdventure = false;
        } else {
            accessService.saveAdventureData(anAdventure, ViewHints.getCurrentUser());
        }
    }

    private VerticalLayout createDetails(final HorizontalLayout titleStartRow) {
        HorizontalLayout statsRow = new HorizontalLayout(startLocation,
                                                         numberOfLocations,
                                                         numberOfItems,
                                                         numberOfPictures,
                                                         numberOfSounds,
                                                         numberOfMessages);
        TextArea longDescription = getNotesArea();
        return new VerticalLayout(titleStartRow, longDescription, statsRow);
    }

    // Only Back and Save of the lifecycle's buttons are shown, in a row with Test. The lifecycle's own row (with
    // Cancel, which carries its Escape) is never added, so Escape goes on Back here and leaves once.
    private VerticalLayout getNaviButtons() {
        Button backButton = lifecycle.buttons().getBack();
        backButton.addClickShortcut(Key.ESCAPE);
        Button saveButton = lifecycle.buttons().getSave();
        final HorizontalLayout testSaveRow = new HorizontalLayout(backButton, testButton, saveButton);
        return new VerticalLayout(menuButton("Vocabulary", VocabularyMenuView.class),
                                  menuButton("Messages", MessagesMenuView.class),
                                  menuButton("System Messages", SystemMessagesView.class),
                                  menuButton("Locations", LocationsMenuView.class),
                                  menuButton("Items", AllItemsMenuView.class),
                                  menuButton("Pictures", PictureMenuView.class),
                                  menuButton("Sounds", SoundMenuView.class),
                                  menuButton("Variables", VariablesMenuView.class),
                                  menuButton("Workflow I", WorkflowOneEditorView.class),
                                  menuButton("Workflow II", WorkflowTwoEditorView.class),
                                  menuButton("Responses", ResponsesEditorView.class),
                                  menuButton("Sub-workflows", SubWorkflowsMenuView.class),
                                  testSaveRow);
    }

    /** Opens one of the adventure's menus; with unsaved changes, leaving asks first (see {@link #beforeLeave}). */
    private Button menuButton(String aText, Class<? extends Component> aView) {
        Button button = new Button(aText, _ -> UI.getCurrent().navigate(
                aView, new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(), adventureData.getId()))));
        menuButtons.add(button);
        return button;
    }

    /** The menus open the stored adventure, so a new one needs its first save before there is anything to open. */
    private void checkIfMenusAvailable() {
        menuButtons.forEach(button -> {
            button.setEnabled(!isNewAdventure);
            button.setTooltipText(isNewAdventure ? "Save the new adventure first." : null);
        });
    }

    private TextField getTitleField() {
        TextField field = new TextField("Title");
        field.setTooltipText("The title of this adventure.");
        field.setErrorMessage("The title is required");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        binder.forField(field).asRequired("You must provide a title.").bind(AdventureData::getTitle, AdventureData::setTitle);
        return field;
    }

    private Select<AdventureFont> getFontSelect() {
        Select<AdventureFont> field = new AdventureFontSelect("Run Font", AdventureFont.DEFAULT.label());
        field.setWidth("230px");
        field.setHelperText("The font of the game text when this adventure is run.");
        field.setTooltipText("Players see the game text in this font. The editors keep the standard font.");
        binder.bind(field, AdventureData::getFont, AdventureData::setFont);
        return field;
    }

    private ComboBox<PictureData> getWorldMapSelect() {
        ComboBox<PictureData> field = new ComboBox<>("World Map");
        field.setItemLabelGenerator(PictureData::getName);
        field.setClearButtonVisible(true);
        field.setWidth("330px");
        field.setHelperText(WORLD_MAP_HELPER);
        field.setTooltipText("Choose one of your pictures as the map of this adventure's world. "
                             + "It is shown on the World page of the locations menu.");
        // The adventure stores only the picture's id; a missing picture (deleted since) shows as no choice.
        binder.bind(field,
                    adventure -> adventure.getWorldMapPictureId() == null
                                 ? null : adventure.getPictureData().get(adventure.getWorldMapPictureId()),
                    (adventure, picture) -> adventure.setWorldMapPictureId(picture == null ? null : picture.getId()));
        return field;
    }

    private TextField getReadOnlyTextField(String aTitle) {
        TextField field = new TextField(aTitle);
        field.setReadOnly(true);
        return field;
    }

    private TextArea getNotesArea() {
        TextArea field = new TextArea("Notes");
        field.setWidth("95%");
        field.setMinHeight("200px");
        field.setMaxHeight("350px");
        field.setTooltipText("Use this to jot down notes about your adventure while developing it.");
        field.setValueChangeMode(ValueChangeMode.EAGER);
        binder.bind(field, AdventureData::getNotes, AdventureData::setNotes);
        return field;
    }

    // The start-location check matters because a run of an adventure with no locations is refused
    // (RunLoader throws AdventureNotRunnableException), and the player would have nowhere to begin without one.
    private void checkIfTestAvailable() {
        if (adventureData == null) {
            return;
        }
        boolean saved = !isNewAdventure && !lifecycle.isDirty();
        boolean canTest = saved && adventureData.hasStartLocation();
        testButton.setEnabled(canTest);
        if (!saved) {
            testButton.setTooltipText("Save your changes before testing.");
        } else {
            testButton.setTooltipText(canTest ? "Play through this adventure." : ViewHints.NO_START_LOCATION_TEXT);
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<String> adventureId = event.getRouteParameters().get(RouteIds.ADVENTURE_ID.getValue());
        if (adventureId.isPresent()) {
            Optional<AdventureData> resolvedAdventure =
                    AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
            if (resolvedAdventure.isEmpty()) {
                return;
            }
            setUpLoadedAdventure(resolvedAdventure.get());
        } else {
            setUpNewEdit();
        }
    }

    private void setUpLoadedAdventure(AdventureData aLoadedAdventure) {
        adventureData = aLoadedAdventure;
        startLocation.setValue(DescriptionTexts.getLocationsShortedDescription(
                adventureData.getLocationData().get(adventureData.getCurrentLocationId())));
        numberOfLocations.setValue(adventureData.getLocationData().size() + "");
        numberOfItems.setValue(AdventureContents.collectAllItems(adventureData).size() + "");
        numberOfMessages.setValue(adventureData.getMessages().size() + "");
        numberOfPictures.setValue(adventureData.getPictureData().size() + "");
        numberOfSounds.setValue(adventureData.getSoundData().size() + "");
        worldMapSelect.setItems(adventureData.getPictureData().values().stream()
                                             .sorted(Comparator.comparing(PictureData::getName,
                                                                          String.CASE_INSENSITIVE_ORDER))
                                             .toList());
        worldMapSelect.setEnabled(true);
        worldMapSelect.setHelperText(WORLD_MAP_HELPER);
        isNewAdventure = false;
        lifecycle.load(adventureData);
        pageTitle = "Edit Adventure: " + adventureData.getTitle();
    }

    private void setUpNewEdit() {
        adventureData = new AdventureData();
        ItemContainerData playerPocket = adventureData.getPlayerPocket();
        playerPocket.getDescriptionData().setShortDescription("your pocket");
        playerPocket.setMaxSize(666);
        // Pictures belong to a saved adventure, so there is nothing to choose from yet.
        worldMapSelect.setItems();
        worldMapSelect.setEnabled(false);
        worldMapSelect.setHelperText(WORLD_MAP_HELPER_NEW);
        isNewAdventure = true;
        lifecycle.load(adventureData);
        pageTitle = "A new adventure awaits!";
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        lifecycle.beforeLeave(event);
    }
}
