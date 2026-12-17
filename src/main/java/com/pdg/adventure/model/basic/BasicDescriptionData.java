package com.pdg.adventure.model.basic;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.mongodb.core.mapping.DBRef;

import com.pdg.adventure.model.Word;

@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class BasicDescriptionData extends BasicData {
    @DBRef
    private Word adjective;
    @DBRef
    private Word noun;

    public String getSafeAdjective() {
        if (adjective != null) {
            return adjective.getText();
        } else {
            return "";
        }
    }

    public String getSafeNoun() {
        if (noun != null) {
            return noun.getText();
        } else {
            return "";
        }
    }
}
