package com.pdg.adventure.model.action;

import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.model.reference.Reference;

/** The message a MesAction shows (the authors see it as "Msg"); same reference as MessageActionData. */
@TypeAlias("action.Mes")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MesActionData extends ActionData {
    private String messageId;

    @Override
    public List<Reference> references() {
        return Reference.of(new Reference(Reference.Kind.MESSAGE, messageId));
    }
}
