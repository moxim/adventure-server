package com.pdg.adventure.view.adventure;

import com.vaadin.flow.component.HasValue;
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
import com.vaadin.flow.data.binder.BinderValidationStatus;
import com.vaadin.flow.data.binder.ValidationException;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.RolesAllowed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureFont;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.view.component.AdventureFontSelect;
import com.pdg.adventure.view.item.AllItemsMenuView;
import com.pdg.adventure.view.location.LocationsMenuView;
import com.pdg.adventure.view.message.MessagesMenuView;
import com.pdg.adventure.view.variable.VariablesMenuView;
import com.pdg.adventure.view.picture.PictureMenuView;
import com.pdg.adventure.view.sound.SoundMenuView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.RouteIds;
import com.pdg.adventure.view.support.ViewSupporter;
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

    private static final Logger LOG = LoggerFactory.getLogger(AdventureEditorView.class);
    private static final String WORLD_MAP_HELPER = "The picture shown as the map of your world. Upload pictures first.";
    private static final String WORLD_MAP_HELPER_NEW =
            "Save the adventure and upload pictures first, then choose the world map here.";

    private final Button saveButton = new Button("Save");
    private final Button testButton = new Button("Test");
    private final TextField startLocation;
    private final TextField numberOfLocations;
    private final TextField numberOfItems;
    private final TextField numberOfMessages;
    private final TextField numberOfPictures;
    private final TextField numberOfSounds;
    private final ComboBox<PictureData> worldMapSelect;
    private final Binder<AdventureData> binder;
    private final transient AdventureAccessService accessService;
    AdventureData adventureData;
    private String pageTitle;
    private boolean isNewAdventure;
    // Binder.hasChanges() can't drive this: in setBean() mode every field edit auto-commits to
    // the bean and clears its changed-bindings set immediately, so hasChanges() is always false
    // by the time a listener observes it. Track "edited since last load/save" ourselves instead.
    private boolean unsavedChanges;

    private static final String NUMBER_TEXT_WIDTH = "120px";

    public AdventureEditorView(AdventureAccessService anAccessService) {

        accessService = anAccessService;
        binder = new Binder<>(AdventureData.class);

        SubMenuButtons result = createSubmenuButtons();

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

        Button backButton = new Button("Back", _ -> HistoryNavigation.navigateUp(AdventuresMenuView.class, binder.hasChanges()));
        backButton.addClickShortcut(Key.ESCAPE);

        saveButton.setEnabled(false);
        saveButton.addClickListener(_ -> validateSave(adventureData));

        testButton.setEnabled(false);
        testButton.addClickListener(_ -> UI.getCurrent().navigate(AdventureRunView.editorTestPath(
                adventureData.getId())));

        final VerticalLayout naviButtons = getNaviButtons(backButton, result);

        HorizontalLayout hl = new HorizontalLayout(naviButtons, details);

        add(hl);
    }

    private VerticalLayout createDetails(final HorizontalLayout titleStartRow) {
        HorizontalLayout statsRow = new HorizontalLayout(startLocation,
                                                         numberOfLocations,
                                                         numberOfItems,
                                                         numberOfPictures,
                                                         numberOfSounds,
                                                         numberOfMessages);
        TextArea longDescription = getNotesArea();
        VerticalLayout details = new VerticalLayout(titleStartRow, longDescription, statsRow);
        return details;
    }

    private VerticalLayout getNaviButtons(final Button backButton, final SubMenuButtons result) {
        final HorizontalLayout testSaveRow = new HorizontalLayout(backButton, testButton, saveButton);
        final VerticalLayout menuRow = new VerticalLayout(result.editVocabularyButton(),
                                                          result.editMessagesButton(),
                                                          result.editSystemMessagesButton(),
                                                          result.editLocationsButton(),
                                                          result.editItemsButton(),
                                                          result.editPicturesButton(),
                                                          result.editSoundsButton(),
                                                          result.editVariablesButton(),
                                                          result.workflowOneButton(), result.workflowTwoButton(),
                                                          result.responsesButton(),
                                                          result.subWorkflowsButton(),
                                                          testSaveRow);
        return menuRow;
    }

    private SubMenuButtons createSubmenuButtons() {
        Button editLocationsButton = new Button("Locations");
        editLocationsButton.addClickListener(_ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(LocationsMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button editVocabularyButton = new Button("Vocabulary", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(VocabularyMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button editItemsButton = new Button("Items", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(AllItemsMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button editPicturesButton = new Button("Pictures", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(PictureMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button editSoundsButton = new Button("Sounds", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(SoundMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button editVariablesButton = new Button("Variables", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(VariablesMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        MessageButtons messageButtons = createMessageButtons();
        WorkflowButtons workFlowButtons = createWorkFlowButtons();

        SubMenuButtons result = new SubMenuButtons(editLocationsButton, editVocabularyButton,
                                                   messageButtons.editMessagesButton(), editItemsButton,
                                                   editPicturesButton, editSoundsButton, messageButtons.editSystemMessagesButton(),
                                                   workFlowButtons.workflowTwoButton(), workFlowButtons.responsesButton(),
                                                   workFlowButtons.workflowOneButton(), editVariablesButton,
                                                   workFlowButtons.subWorkflowsButton());
        return result;
    }

    private MessageButtons createMessageButtons() {
        Button editMessagesButton = new Button("Messages", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(MessagesMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button editSystemMessagesButton = new Button("System Messages", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(SystemMessagesView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        MessageButtons messageButtons = new MessageButtons(editMessagesButton, editSystemMessagesButton);
        return messageButtons;
    }

    private record MessageButtons(Button editMessagesButton, Button editSystemMessagesButton) {
    }

    private WorkflowButtons createWorkFlowButtons() {
        Button workflowOneButton = new Button("Workflow I", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(WorkflowOneEditorView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button workflowTwoButton = new Button("Workflow II", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(WorkflowTwoEditorView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button responsesButton = new Button("Responses", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(ResponsesEditorView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        Button subWorkflowsButton = new Button("Sub-workflows", _ -> {
            if (binder.writeBeanIfValid(adventureData)) {
                UI.getCurrent().navigate(SubWorkflowsMenuView.class,
                                         new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                            adventureData.getId())));
            }
        });

        WorkflowButtons createWorkFlowButtons = new WorkflowButtons(workflowOneButton, workflowTwoButton,
                                                                    responsesButton, subWorkflowsButton);
        return createWorkFlowButtons;
    }

    private record WorkflowButtons(Button workflowOneButton, Button workflowTwoButton, Button responsesButton,
                                   Button subWorkflowsButton) {
    }

    private record SubMenuButtons(Button editLocationsButton, Button editVocabularyButton, Button editMessagesButton, Button editItemsButton, Button editPicturesButton, Button editSoundsButton, Button editSystemMessagesButton, Button workflowTwoButton, Button responsesButton, Button workflowOneButton, Button editVariablesButton, Button subWorkflowsButton) {
    }

    private void validateSave(AdventureData adventureData) {
        try {
            binder.writeBean(adventureData);
            BinderValidationStatus<AdventureData> status = binder.validate();

            if (isNewAdventure) {
                accessService.createAdventure(adventureData, ViewSupporter.getCurrentUser());
                isNewAdventure = false;
            } else {
                accessService.saveAdventureData(adventureData, ViewSupporter.getCurrentUser());
            }
            saveButton.setEnabled(false);
            unsavedChanges = false;
            // Deliberately not calling checkIfSaveAvailable(): its validity-only check would
            // immediately re-enable saveButton, which just went false above.
            checkIfTestAvailable();
        } catch (ValidationException ve) {
            LOG.error(ve.getMessage());
        } catch (RuntimeException e) {
            LOG.error(e.getMessage());
        }
    }


    private TextField getTitleField() {
        TextField field = new TextField("Title");
        field.setTooltipText("The title of this adventure.");
        field.setErrorMessage("The title is required");
        binder.forField(field).asRequired("You must provide a title.");
        binder.forField(field).bind(AdventureData::getTitle, AdventureData::setTitle);
        field.addValueChangeListener(this::onFieldValueChanged);
        return field;
    }

    private Select<AdventureFont> getFontSelect() {
        Select<AdventureFont> field = new AdventureFontSelect("Run Font", AdventureFont.DEFAULT.label());
        field.setWidth("230px");
        field.setHelperText("The font of the game text when this adventure is run.");
        field.setTooltipText("Players see the game text in this font. The editors keep the standard font.");
        binder.bind(field, AdventureData::getFont, AdventureData::setFont);
        field.addValueChangeListener(this::onFieldValueChanged);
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
        field.addValueChangeListener(this::onFieldValueChanged);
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
        field.addValueChangeListener(this::onFieldValueChanged);
        binder.bind(field, AdventureData::getNotes, AdventureData::setNotes);
        return field;
    }

    // Programmatic value changes (binder.setBean() populating fields on load) fire with
    // isFromClient() == false; only a real edit should mark the adventure dirty.
    private void onFieldValueChanged(HasValue.ValueChangeEvent<?> event) {
        if (event.isFromClient()) {
            unsavedChanges = true;
        }
        checkIfSaveAvailable();
    }

    private void checkIfSaveAvailable() {
        if (binder.validate().isOk()) {
            saveButton.setEnabled(!binder.getBean().getTitle().isEmpty());
        }
        checkIfTestAvailable();
    }

    // The start-location check matters because LoadAdventureAction silently fails to load an adventure with no
    // locations (returns normally instead of throwing), and the player would have nowhere to begin without one.
    private void checkIfTestAvailable() {
        boolean saved = !isNewAdventure && !unsavedChanges;
        boolean canTest = saved && adventureData.hasStartLocation();
        testButton.setEnabled(canTest);
        if (!saved) {
            testButton.setTooltipText("Save your changes before testing.");
        } else {
            testButton.setTooltipText(canTest ? "Play through this adventure." : ViewSupporter.NO_START_LOCATION_TEXT);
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
        checkIfSaveAvailable();
    }

    private void setUpLoadedAdventure(AdventureData aLoadedAdventure) {
        adventureData = aLoadedAdventure;
        startLocation.setValue(ViewSupporter.getLocationsShortedDescription(
                adventureData.getLocationData().get(adventureData.getCurrentLocationId())));
        numberOfLocations.setValue(adventureData.getLocationData().size() + "");
        numberOfItems.setValue(ViewSupporter.getItemLocationPairs(adventureData.getLocationData().values()).size() + "");
        numberOfMessages.setValue(adventureData.getMessages().size() + "");
        numberOfPictures.setValue(adventureData.getPictureData().size() + "");
        numberOfSounds.setValue(adventureData.getSoundData().size() + "");
        worldMapSelect.setItems(adventureData.getPictureData().values().stream()
                                             .sorted(Comparator.comparing(PictureData::getName,
                                                                          String.CASE_INSENSITIVE_ORDER))
                                             .toList());
        worldMapSelect.setEnabled(true);
        worldMapSelect.setHelperText(WORLD_MAP_HELPER);
        binder.setBean(adventureData);
        isNewAdventure = false;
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
        binder.setBean(adventureData);
        isNewAdventure = true;
        pageTitle = "A new adventure awaits!";
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        AdventuresMainLayout.checkIfUserWantsToLeavePage(event, binder.hasChanges());
    }
}
