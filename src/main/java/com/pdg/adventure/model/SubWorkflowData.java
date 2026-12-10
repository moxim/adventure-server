package com.pdg.adventure.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

import com.pdg.adventure.model.basic.BasicData;

/** A named table of entries that other tables call; the entries keep the author's order. */
@Data
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SubWorkflowData extends BasicData {
    private String name;
    private List<CommandData> commands = new ArrayList<>();
}
