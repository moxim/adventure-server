package com.pdg.adventure.model;

import lombok.Data;
import org.springframework.data.mongodb.core.mapping.Field;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
public class WorkflowData implements Serializable {
    private static final long serialVersionUID = 20261210170000L;

    private List<CommandData> commands = new ArrayList<>();
    private List<CommandData> interceptorCommands = new ArrayList<>();
    /** Workflow I, run after a location is described. The stored name is older than the term. */
    @Field("arrivalProcesses")
    private List<CommandData> workflowOne = new ArrayList<>();
}
