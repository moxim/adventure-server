package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.Picture")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PictureActionData extends ActionData {
    private String pictureId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.PICTURE, pictureId));
    }
}
