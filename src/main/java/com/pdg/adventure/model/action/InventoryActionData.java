package com.pdg.adventure.model.action;

import org.springframework.data.annotation.TypeAlias;

import lombok.Data;
import lombok.EqualsAndHashCode;


@TypeAlias("action.Inventory")
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class InventoryActionData extends ActionData {
}
