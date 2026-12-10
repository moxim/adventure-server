package com.pdg.adventure.model;

import lombok.Data;
import org.springframework.data.mongodb.core.mapping.Field;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Data
public class WorkflowData implements Serializable {
    private static final long serialVersionUID = 20261210200000L;

    private List<CommandData> commands = new ArrayList<>();
    private List<CommandData> interceptorCommands = new ArrayList<>();
    /** Workflow I, run after a location is described. The stored name is older than the term. */
    @Field("arrivalProcesses")
    private List<CommandData> workflowOne = new ArrayList<>();
    /** The named tables an author calls from other tables. */
    private List<SubWorkflowData> subWorkflows = new ArrayList<>();

    public Optional<SubWorkflowData> findSubWorkflow(String anId) {
        return subWorkflows.stream().filter(subWorkflow -> Objects.equals(subWorkflow.getId(), anId)).findFirst();
    }
}
