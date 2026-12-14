package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;

@TypeAlias("action.Message")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class MessageActionData extends ActionData {
    private String messageId;
}
