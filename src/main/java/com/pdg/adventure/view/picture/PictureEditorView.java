package com.pdg.adventure.view.picture;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.*;
import com.vaadin.flow.server.streams.UploadEvent;
import jakarta.annotation.security.RolesAllowed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.storage.service.PictureService;
import com.pdg.adventure.view.adventure.AdventuresMainLayout;
import com.pdg.adventure.view.component.ResetBackSaveView;
import com.pdg.adventure.view.support.AdventureRouteResolver;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.PictureGrid;
import com.pdg.adventure.view.support.RouteIds;

@Route(value = "author/adventures/:adventureId/pictures/:pictureId/edit", layout = PicturesMainLayout.class)
@RouteAlias(value = "author/adventures/:adventureId/pictures/new", layout = PicturesMainLayout.class)
@RolesAllowed("ROLE_AUTHOR")
@StyleSheet("styles/world-map.css")
public class PictureEditorView extends VerticalLayout
        implements HasDynamicTitle, BeforeLeaveObserver, BeforeEnterObserver {

    private static final Logger LOG = LoggerFactory.getLogger(PictureEditorView.class);
    private static final int MAX_FILE_SIZE_BYTES = 2 * 1024 * 1024;

    private final transient AdventureService adventureService;
    private final transient PictureService pictureService;
    private final transient AdventureAccessService accessService;
    private final Binder<PictureViewModel> binder;
    private final Image preview = new Image();
    private final Div previewFrame = new Div(preview, PictureGrid.createOverlay());
    private final Upload upload;

    private Button saveButton;
    private Button resetButton;
    private String pageTitle;
    private boolean hasPendingUpload;
    private byte[] pendingContent;
    private String pendingContentType;

    private transient String pictureId;
    private transient PictureData pictureData;
    private transient PictureViewModel pvm;
    private transient AdventureData adventureData;

    public PictureEditorView(AdventureService anAdventureService, PictureService aPictureService,
                             AdventureAccessService anAccessService) {
        setSizeFull();

        adventureService = anAdventureService;
        pictureService = aPictureService;
        accessService = anAccessService;
        binder = new Binder<>(PictureViewModel.class);

        pictureData = new PictureData();
        pictureId = pictureData.getId();

        TextField nameField = new TextField("Name");
        nameField.setWidthFull();

        upload = new Upload(this::handleUpload);
        upload.setAcceptedMimeTypes("image/png", "image/webp", "image/jpeg");
        upload.setMaxFileSize(MAX_FILE_SIZE_BYTES);
        upload.setMaxFiles(1);

        // The frame hugs the drawn picture and the grid covers the frame, so the grid's cells are the cells the run view
        // turns a click into (the picture is shown in its own proportions, as the run view shows it).
        preview.getStyle().set("display", "block").set("max-width", "100%").set("max-height", "min(720px, 60vh)")
               .set("width", "auto").set("height", "auto");
        previewFrame.getStyle().set("position", "relative").set("width", "fit-content").set("max-width", "100%");
        previewFrame.setVisible(false);

        upload.addFileRejectedListener(event -> {
            Notification notification = Notification.show(event.getErrorMessage(), 5000,
                                                           Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        });

        final ResetBackSaveView resetBackSaveView = setUpNavigationButtons();

        binder.forField(nameField).asRequired("Name is required")
              .bind(PictureViewModel::getName, PictureViewModel::setName);

        binder.addStatusChangeListener(event -> {
            boolean isValid = event.getBinder().isValid()
                               && (pictureData.imageBytes() != null || pendingContent != null);
            boolean hasChanges = event.getBinder().hasChanges() || hasPendingUpload;
            saveButton.setEnabled(hasChanges && isValid);
            resetButton.setEnabled(hasChanges);
        });

        setMargin(true);
        setPadding(true);

        add(nameField, upload, previewFrame, resetBackSaveView);
    }

    /**
     * Receives one uploaded file. Runs on the request thread without the UI lock, so the checks only
     * look at the bytes and the UI is touched solely through {@code access}. The failure messages are
     * shown as notifications rather than via {@link UploadEvent#reject(String)}: the upload component
     * only turns browser-side rejections into its file-rejected event.
     * Package-private so a browserless test can drive it with a mocked {@link UploadEvent}.
     */
    void handleUpload(UploadEvent event) {
        byte[] bytes;
        try (InputStream in = event.getInputStream()) {
            // One byte more than allowed, so an oversized file is noticed without buffering all of it.
            bytes = in.readNBytes(MAX_FILE_SIZE_BYTES + 1);
        } catch (IOException e) {
            LOG.error("Failed to read uploaded picture", e);
            showUploadError(event.getUI(), "Could not read the uploaded file.");
            return;
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            showUploadError(event.getUI(), "Pictures must be less than 2MB in size");
            return;
        }
        String sniffedContentType = sniffContentType(bytes);
        if (sniffedContentType == null) {
            showUploadError(event.getUI(), "The uploaded file is not a recognized PNG, JPEG, or WebP image.");
            return;
        }
        event.getUI().access(() -> {
            stagePendingUpload(bytes, sniffedContentType);
            saveButton.setEnabled(binder.isValid());
        });
    }

    private static void showUploadError(UI aUi, String aMessage) {
        aUi.access(() -> {
            Notification notification = Notification.show(aMessage, 5000, Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        });
    }

    private static String sniffContentType(byte[] bytes) {
        if (bytes.length >= 8 && bytes[0] == (byte) 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
            return "image/png";
        }
        if (bytes.length >= 3 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF) {
            return "image/jpeg";
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
            && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    // Package-private so a browserless test can exercise the real staging path directly, since
    // driving Vaadin's Upload component end-to-end is impractical in that environment.
    void stagePendingUpload(byte[] bytes, String contentType) {
        pendingContent = bytes;
        pendingContentType = contentType;
        hasPendingUpload = true;
        updatePreview();
    }

    private void updatePreview() {
        byte[] content = pendingContent != null ? pendingContent : pictureData.imageBytes();
        if (content == null) {
            previewFrame.setVisible(false);
            return;
        }
        String contentType = pendingContent != null ? pendingContentType : pictureData.getContentType();
        preview.setSrc(event -> {
            event.inline();
            event.setContentType(contentType);
            event.getOutputStream().write(content);
        });
        previewFrame.setVisible(true);
    }

    private ResetBackSaveView setUpNavigationButtons() {
        final ResetBackSaveView resetBackSaveView = new ResetBackSaveView();

        Button backButton = resetBackSaveView.getBack();
        saveButton = resetBackSaveView.getSave();
        resetButton = resetBackSaveView.getReset();
        resetButton.setEnabled(false);
        saveButton.setEnabled(false);

        backButton.addClickListener(_ -> navigateBack());
        saveButton.addClickListener(_ -> validateSave(pvm));
        resetButton.addClickListener(_ -> {
            binder.readBean(pvm);
            hasPendingUpload = false;
            pendingContent = null;
            pendingContentType = null;
            updatePreview();
        });
        resetBackSaveView.getCancel().addClickShortcut(Key.ESCAPE);

        return resetBackSaveView;
    }

    private void navigateBack() {
        HistoryNavigation.navigateUp(PictureMenuView.class,
                                     new RouteParameters(new RouteParam(RouteIds.ADVENTURE_ID.getValue(),
                                                                        adventureData.getId())),
                                     binder.hasChanges() || hasPendingUpload);
    }

    private void validateSave(PictureViewModel aPictureViewModel) {
        try {
            if (binder.validate().isOk() && (pictureData.imageBytes() != null || pendingContent != null)) {
                if (hasPendingUpload) {
                    pictureData.setContentType(pendingContentType);
                }
                binder.writeBean(aPictureViewModel);
                final PictureData data = aPictureViewModel.getData();
                adventureData.getPictureData().put(aPictureViewModel.getId(), data);
                pictureService.save(data, hasPendingUpload ? pendingContent : null);
                adventureService.saveAdventureData(adventureData);
                hasPendingUpload = false;
                saveButton.setEnabled(false);
            }
        } catch (Exception e) {
            LOG.error(e.getMessage());
            Notification notification = Notification.show("Could not save the picture: " + e.getMessage(), 5000,
                                                           Notification.Position.MIDDLE);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Optional<AdventureData> resolvedAdventure = AdventureRouteResolver.resolveAdventureOrForward(event, accessService);
        if (resolvedAdventure.isEmpty()) {
            return;
        }
        final Optional<String> optionalPictureId = event.getRouteParameters().get(RouteIds.PICTURE_ID.getValue());
        optionalPictureId.ifPresent(id -> pictureId = id);
        setData(resolvedAdventure.get());
        pageTitle = optionalPictureId.isPresent() ? "Edit Picture: " + pictureData.getName() : "New Picture";
    }

    @Override
    public String getPageTitle() {
        return pageTitle;
    }

    @Override
    public void beforeLeave(BeforeLeaveEvent event) {
        AdventuresMainLayout.checkIfUserWantsToLeavePage(event, binder.hasChanges() || hasPendingUpload);
    }

    private void setData(AdventureData anAdventureData) {
        adventureData = anAdventureData;
        pictureData = adventureData.getPictureData().getOrDefault(pictureId, new PictureData());
        pictureId = pictureData.getId();

        saveButton.setEnabled(false);
        hasPendingUpload = false;
        pendingContent = null;
        pendingContentType = null;
        pvm = new PictureViewModel(pictureData);
        pvm.setAdventureId(adventureData.getId());

        binder.readBean(pvm);
        updatePreview();
    }
}
