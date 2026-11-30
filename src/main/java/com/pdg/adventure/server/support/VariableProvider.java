package com.pdg.adventure.server.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.pdg.adventure.server.exception.ConfigurationException;

/**
 * Plain POJO, not a Spring bean - its single instance is registered via
 * {@link com.pdg.adventure.server.AdventureConfig#allVariables()}, matching the pattern used by
 * the other shared game-state holders ({@code Vocabulary}, {@code MessagesHolder}, etc.).
 * Component-scanning this class in addition would register a second, independent instance,
 * silently splitting variable writers from readers.
 * <p>
 * Holds all variables of the loaded adventure: those the author defined (loaded by
 * {@code VariableMapper} when an adventure is mapped, via {@link #define}) as well as any the engine
 * creates on the fly (e.g. {@code VISITED}, or {@code TURNS}, which every run starts at 0 and the game loop counts up).
 * Reading an unknown name still yields 0.
 */
public class VariableProvider implements Serializable {
    @Serial
    private static final long serialVersionUID = 20261008130300L;

    private static final Logger LOG = LoggerFactory.getLogger(VariableProvider.class);

    public static final String VISITED_VARIABLE_NAME = "VISITED";

    /** The number of turns the player has taken: PAW's flags 31 and 32, kept as one variable. */
    public static final String TURNS_VARIABLE_NAME = "TURNS";

    /**
     * Steers the question the game asks when it waits for input: PAW's flag 42. 0 (the start value) leaves the choice
     * to chance; a value from 2 on picks system message 2 to 5, see {@code AdventureRunSession#prompt()}.
     */
    public static final String PROMPT_VARIABLE_NAME = "PROMPT";

    /** The seconds the player may do nothing before the game moves on: PAW's flag 48. 0 (the start value) is off. */
    public static final String TIMEOUT_SECONDS_VARIABLE_NAME = "TIMEOUT_SECONDS";

    /**
     * 1 (any value but 0) if the countdown runs only while nothing has been typed, 0 if every key press starts it again:
     * option 1 of PAW's flag 49.
     */
    public static final String TIMEOUT_START_ONLY_VARIABLE_NAME = "TIMEOUT_START_ONLY";

    private final Map<String, Integer> variables;

    public VariableProvider() {
        this(new HashMap<>());
    }

    public VariableProvider(Map<String, Integer> aBagOfVariables) {
        variables = new HashMap<>(aBagOfVariables);
    }

    /**
     * Registers a variable and its current value, replacing any variable of the same name.
     */
    public void define(Variable aVariable) {
        set(aVariable.name(), aVariable.value());
    }

    public void set(String aName, int aValue) {
        variables.put(aName, aValue);
    }

    /**
     * Adds one to the variable, which counts from 0 if it does not exist yet.
     *
     * @return the new value
     */
    public int increment(String aName) {
        return variables.merge(aName, 1, Integer::sum);
    }

    public boolean isDefined(String aName) {
        return variables.containsKey(aName);
    }

    public Collection<Variable> getAll() {
        return variables.entrySet()
                        .stream()
                        .map(entry ->
                                     new Variable(entry.getKey(), entry.getValue()))
                       .toList();
    }

    public Map<String, Integer> getAllAsMap() {
        return new HashMap<>(variables);
    }

    /**
     * Forgets every variable, e.g. before the next adventure's variables are defined.
     */
    public void clear() {
        variables.clear();
    }

    public Optional<Variable> get(String aName) {
        if (variables.containsKey(aName)) {
            return Optional.of(new Variable(aName, variables.get(aName)));
        }
        return Optional.empty();
    }

    public Variable findVariableOrThrow(final String aName) {
        return get(aName).orElseThrow(() -> {
            String errorText = "Variable " + aName + " does not exist!";
            ConfigurationException ce = new ConfigurationException(errorText);
            LOG.warn(errorText, ce);
            return ce;
        });
    }

}
