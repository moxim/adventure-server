package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

@TypeAlias("action.Message")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MessageActionData extends ActionData {
    private String messageId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.MESSAGE, messageId));
    }
}
