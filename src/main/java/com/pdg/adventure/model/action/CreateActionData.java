package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;


@TypeAlias("action.Create")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class CreateActionData extends ActionData {
    private String thingId;
    private String containerProviderId; // i.e. location.id or thing.id
}
