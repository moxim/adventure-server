package com.pdg.adventure.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.io.Serializable;

/**
 * The image bytes of one {@link PictureData}, kept in a document of their own so that loading an adventure never loads
 * images: {@link PictureData#getPictureContent()} is a lazy reference that is only resolved when a picture is shown.
 */
@Document(collection = "picturecontent")
@Data
public class PictureContentData implements Serializable {
    @Id
    private String id;
    private byte[] content;
}
