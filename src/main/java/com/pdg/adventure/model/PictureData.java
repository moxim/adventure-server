package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.springframework.data.mongodb.core.mapping.DBRef;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import com.pdg.adventure.model.basic.BasicData;
import com.pdg.adventure.server.storage.mongo.CascadeDelete;

/**
 * One picture of an adventure, as the author uploads it. The adventure references its pictures eagerly; the image
 * bytes sit behind the lazy {@link #pictureContent} reference and go away with the picture, so loading an adventure
 * never loads images (an adventure can hold hundreds of them).
 */
@Document(collection = "pictures")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PictureData extends BasicData {
    private String adventureId;
    private String name;
    private String contentType;

    @DBRef(lazy = true)
    @CascadeDelete
    @ToString.Exclude
    private PictureContentData pictureContent;

    /**
     * The bytes of a picture stored before they got a document of their own: they were part of the picture document,
     * under the name {@code content}. Only read, never written: {@code PictureContentMigration} moves them at
     * startup, and saving the picture through {@code PictureService} does so too.
     */
    @Field("content")
    @ToString.Exclude
    private byte[] legacyContent;

    /** The image bytes, which resolves the lazy {@link #pictureContent} reference; {@code null} when there are none. */
    public byte[] imageBytes() {
        if (pictureContent != null) {
            return pictureContent.getContent();
        }
        return legacyContent;
    }
}
