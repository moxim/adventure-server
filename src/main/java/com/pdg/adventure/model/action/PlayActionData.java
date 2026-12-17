package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.Play")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PlayActionData extends ActionData {
    private String soundId;
    /** How many times the sound plays in a row (1 to 99); 0 stops every copy of it. */
    private Integer times;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.SOUND, soundId));
    }
}
