package com.pdg.adventure.server.storage.service;

import com.github.f4b6a3.ulid.Ulid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.PictureContentData;
import com.pdg.adventure.model.PictureData;
import com.pdg.adventure.server.storage.mongo.CascadeDeleteHelper;
import com.pdg.adventure.server.storage.repository.PictureContentRepository;
import com.pdg.adventure.server.storage.repository.PictureRepository;

/** Saving and deleting pictures: the metadata document and the separate document holding the image bytes. */
@Service
public class PictureService {
    private static final Logger LOG = LoggerFactory.getLogger(PictureService.class);

    private final PictureRepository pictureRepository;
    private final PictureContentRepository contentRepository;
    private final CascadeDeleteHelper cascadeDeleteHelper;

    public PictureService(PictureRepository aPictureRepository, PictureContentRepository aContentRepository,
                          CascadeDeleteHelper aCascadeDeleteHelper) {
        pictureRepository = aPictureRepository;
        contentRepository = aContentRepository;
        cascadeDeleteHelper = aCascadeDeleteHelper;
    }

    /**
     * Saves the picture. With new bytes, they are stored first (reusing the picture's existing content document, which
     * resolves its lazy reference once); with {@code null} the stored bytes stay as they are, e.g. when only the name
     * changed. A picture that still carries its bytes inline (stored before they got a document of their own) has them
     * moved to a content document on this save, whatever else changed.
     */
    public void save(PictureData aPicture, byte[] aNewContentOrNull) {
        LOG.info("Saving picture: {}", aPicture.getId());
        byte[] toStore = aNewContentOrNull != null ? aNewContentOrNull : aPicture.getLegacyContent();
        if (toStore != null) {
            PictureContentData content = aPicture.getPictureContent() != null ? aPicture.getPictureContent()
                                                                                : new PictureContentData();
            if (content.getId() == null) {
                content.setId(Ulid.fast().toString().toLowerCase());
            }
            content.setContent(toStore);
            contentRepository.save(content);
            aPicture.setPictureContent(content);
            aPicture.setLegacyContent(null);
        }
        pictureRepository.save(aPicture);
    }

    /** Deletes the picture and, through the cascade, its image bytes. */
    public void delete(String aPictureId) {
        LOG.info("Deleting picture: {}", aPictureId);
        pictureRepository.findById(aPictureId).ifPresentOrElse(picture -> {
            cascadeDeleteHelper.cascadeDelete(picture);
            pictureRepository.delete(picture);
        }, () -> LOG.warn("Picture not found for deletion: {}", aPictureId));
    }
}
