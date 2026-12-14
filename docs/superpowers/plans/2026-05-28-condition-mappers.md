# Condition Mappers Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement 7 missing condition mappers (plus 1 model change and @Getter additions) to complete the bidirectional mapping between `PreConditionData` subclasses and their runtime `AbstractCondition` counterparts.

**Architecture:** Option A — All 7 mappers extend `PreConditionMapper<DO, BO>`, call `aMapperSupporter.registerMapper(...)` in their constructor, and are annotated `@Service @AutoRegisterMapper`. Leaf conditions use priority 20; composite conditions (And, Or) use priority 10.

**Tech Stack:** Java 25, Spring Boot, Lombok (`@Data`, `@Getter`), JUnit 5 + AssertJ + Mockito, Maven

---

## File Map


**Modified — BO conditions (add `@Getter` on fields needed by mapToDO):**
- `server/src/main/java/com/pdg/adventure/server/condition/EqualsCondition.java` — `@Getter` on `variableName`, `value`
- `server/src/main/java/com/pdg/adventure/server/condition/GreaterThanCondition.java` — `@Getter` on `variableName`, `value`
- `server/src/main/java/com/pdg/adventure/server/condition/LessThanCondition.java` — `@Getter` on `variableName`, `value`
- `server/src/main/java/com/pdg/adventure/server/condition/SameCondition.java` — `@Getter` on `variableNameOne`, `variableNameTwo`
- `server/src/main/java/com/pdg/adventure/server/condition/WornCondition.java` — `@Getter` on `thing`
- `server/src/main/java/com/pdg/adventure/server/condition/PlayerAtCondition.java` — `@Getter` on `location`
- `server/src/main/java/com/pdg/adventure/server/condition/ItemAtCondition.java` — `@Getter` on `thing`, `location`

**Created — mappers:**
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapper.java`
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapper.java`
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapper.java`
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/SameConditionMapper.java`
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/WornConditionMapper.java`
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapper.java`
- `server/src/main/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapper.java`

**Created — tests:**
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapperTest.java`
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapperTest.java`
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapperTest.java`
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/SameConditionMapperTest.java`
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/WornConditionMapperTest.java`
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapperTest.java`
- `server/src/test/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapperTest.java`

---

## Background: Key Patterns

**`CarriedConditionMapper` is the canonical leaf mapper template.** Every leaf mapper follows this structure:

```java
@Service
@AutoRegisterMapper(priority = 20, description = "XCondition mapper")
public class XConditionMapper extends PreConditionMapper<XConditionData, XCondition> {

    private final /* deps */ dep;

    public XConditionMapper(MapperSupporter aMapperSupporter, /* other deps */) {
        super(aMapperSupporter);
        dep = ...;
        aMapperSupporter.registerMapper(XConditionData.class, XCondition.class, this);
    }

    @Override
    public XCondition mapToBO(XConditionData data) {
        XCondition result = new XCondition(/* resolved args */);
        result.setId(data.getId());
        return result;
    }

    @Override
    public XConditionData mapToDO(XCondition condition) {
        XConditionData result = new XConditionData();
        result.set...(...);
        result.setId(condition.getId());
        return result;
    }
}
```

**`NotConditionMapper` is the canonical composite mapper template.** 
---

## Task 2: Add @Getter to BO Condition Classes

**Files:**
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/EqualsCondition.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/GreaterThanCondition.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/LessThanCondition.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/SameCondition.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/WornCondition.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/PlayerAtCondition.java`
- Modify: `server/src/main/java/com/pdg/adventure/server/condition/ItemAtCondition.java`

- [ ] **Step 1: Update `EqualsCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.support.Variable;
import com.pdg.adventure.server.support.VariableProvider;

public class EqualsCondition extends AbstractVariableCondition {

    @Getter
    private final String variableName;
    @Getter
    private final String value;

    public EqualsCondition(String aVariableName, String aValue, VariableProvider aVariableProvider) {
        super(aVariableProvider);
        variableName = aVariableName;
        value = aValue;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        final Variable envVariable = getVariable(variableName);
        if (envVariable.value().equals(value)) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        return result;
    }
}
```

- [ ] **Step 2: Update `GreaterThanCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.exception.ConfigurationException;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.support.Variable;
import com.pdg.adventure.server.support.VariableProvider;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class GreaterThanCondition extends AbstractVariableCondition {

    @Getter
    private final String variableName;
    @Getter
    private final Number value;

    public GreaterThanCondition(String aVariableName, Number aValue, VariableProvider aVariableProvider) {
        super(aVariableProvider);
        variableName = aVariableName;
        value = aValue;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        final Variable envVariable = getVariable(variableName);
        int envVal;
        try {
            envVal = Integer.parseInt(envVariable.value());
        } catch (NumberFormatException _) {
            throw new ConfigurationException("This variable does not contain a number: " + variableName);
        }
        int iVal;
        try {
            iVal = Integer.parseInt(value.toString());
        } catch (NumberFormatException _) {
            throw new ConfigurationException("This value is not a number: " + value);
        }
        if (envVal > iVal) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        return result;
    }
}
```

- [ ] **Step 3: Update `LessThanCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.exception.ConfigurationException;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.support.Variable;
import com.pdg.adventure.server.support.VariableProvider;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class LessThanCondition extends AbstractVariableCondition {

    @Getter
    private final String variableName;
    @Getter
    private final Number value;

    public LessThanCondition(String aVariableName, Number aValue, VariableProvider aVariableProvider) {
        super(aVariableProvider);
        variableName = aVariableName;
        value = aValue;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        final Variable envVariable = getVariable(variableName);
        int envVal;
        try {
            envVal = Integer.parseInt(envVariable.value());
        } catch (NumberFormatException _) {
            throw new ConfigurationException("This variable does not contain a number: " + variableName);
        }
        int iVal;
        try {
            iVal = Integer.parseInt(value.toString());
        } catch (NumberFormatException _) {
            throw new ConfigurationException("This value is not a number: " + value);
        }
        if (envVal < iVal) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        return result;
    }
}
```

- [ ] **Step 4: Update `SameCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.support.VariableProvider;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SameCondition extends AbstractVariableCondition {

    @Getter
    private final String variableNameOne;
    @Getter
    private final String variableNameTwo;

    public SameCondition(String aVariableNameOne, String aVariableNameTwo, VariableProvider aVariableProvider) {
        super(aVariableProvider);
        variableNameOne = aVariableNameOne;
        variableNameTwo = aVariableNameTwo;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();

        if (variableProvider.get(variableNameOne).equals(variableProvider.get(variableNameTwo))) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }

        return result;
    }
}
```

- [ ] **Step 5: Update `WornCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.api.Wearable;
import com.pdg.adventure.server.parser.CommandExecutionResult;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class WornCondition extends AbstractCondition {

    @Getter
    private final Wearable thing;

    public WornCondition(Wearable aThing) {
        thing = aThing;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (thing.isWorn()) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        } else {
            result.setResultMessage(SystemMessageKey.SM50.defaultText().formatted(thing.getEnrichedBasicDescription()));
        }
        return result;
    }
}
```

- [ ] **Step 6: Update `PlayerAtCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.CommandExecutionResult;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class PlayerAtCondition extends AbstractCondition {

    @Getter
    private final Location location;
    private final transient GameContext gameContext;

    public PlayerAtCondition(Location aLocation, GameContext aGameContext) {
        location = aLocation;
        gameContext = aGameContext;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (gameContext.getCurrentLocation().equals(location)) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        return result;
    }
}
```

- [ ] **Step 7: Update `ItemAtCondition`**

Replace the entire file content:

```java
package com.pdg.adventure.server.condition;

import lombok.Getter;
import lombok.EqualsAndHashCode;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.parser.CommandExecutionResult;
import com.pdg.adventure.server.tangible.Item;

@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class ItemAtCondition extends AbstractCondition {

    @Getter
    private final Location location;
    @Getter
    private final Item thing;

    public ItemAtCondition(Item aThing, Location aLocation) {
        thing = aThing;
        location = aLocation;
    }

    @Override
    public ExecutionResult check() {
        ExecutionResult result = new CommandExecutionResult();
        if (location.contains(thing)) {
            result.setExecutionState(ExecutionResult.State.SUCCESS);
        }
        return result;
    }
}
```

- [ ] **Step 8: No op**

- [ ] **Step 9: No op**

- [ ] **Step 10: Verify compilation**

```bash
cd server && mvn compile -q 2>&1 | tail -10
```

Expected: no output (clean compile).

- [ ] **Step 11: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/condition/EqualsCondition.java \
  src/main/java/com/pdg/adventure/server/condition/GreaterThanCondition.java \
  src/main/java/com/pdg/adventure/server/condition/LessThanCondition.java \
  src/main/java/com/pdg/adventure/server/condition/SameCondition.java \
  src/main/java/com/pdg/adventure/server/condition/WornCondition.java \
  src/main/java/com/pdg/adventure/server/condition/PlayerAtCondition.java \
  src/main/java/com/pdg/adventure/server/condition/ItemAtCondition.java
git commit -m "feat: add @Getter to condition BO fields required by mapToDO"
```

---

## Task 3: EqualsConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapperTest.java`

`EqualsConditionData` has `final` fields — its only constructor is `new EqualsConditionData(String variableName, String value)`. The `id` field is inherited and mutable, so `setId()` works after construction. `EqualsCondition` fields are accessed via the `@Getter` annotations added in Task 2.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.server.condition.EqualsCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.support.VariableProvider;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EqualsConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private VariableProvider variableProvider;

    private EqualsConditionMapper mapper;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        when(mapperSupporter.getVariableProvider()).thenReturn(variableProvider);
        mapper = new EqualsConditionMapper(mapperSupporter);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts EqualsConditionData to EqualsCondition")
    void mapToBO_shouldConvertEqualsConditionDataToEqualsCondition() {
        EqualsConditionData data = new EqualsConditionData("score", "100");
        data.setId("equals-001");

        EqualsCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("equals-001");
        assertThat(result.getVariableName()).isEqualTo("score");
        assertThat(result.getValue()).isEqualTo("100");
    }

    @Test
    @DisplayName("Test 2: mapToBO - passes VariableProvider from MapperSupporter to condition")
    void mapToBO_shouldPassVariableProviderToCondition() {
        EqualsConditionData data = new EqualsConditionData("lives", "3");

        EqualsCondition result = mapper.mapToBO(data);

        assertThat(result.getVariableProvider()).isEqualTo(variableProvider);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts EqualsCondition to EqualsConditionData")
    void mapToDO_shouldConvertEqualsConditionToEqualsConditionData() {
        EqualsCondition condition = new EqualsCondition("level", "5", variableProvider);
        condition.setId("equals-002");

        EqualsConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("equals-002");
        assertThat(result.getVariableName()).isEqualTo("level");
        assertThat(result.getValue()).isEqualTo("5");
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        EqualsCondition condition1 = new EqualsCondition("x", "1", variableProvider);
        condition1.setId("equals-id-001");

        EqualsCondition condition2 = new EqualsCondition("x", "1", variableProvider);
        condition2.setId("equals-id-002");

        EqualsConditionData result1 = mapper.mapToDO(condition1);
        EqualsConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("equals-id-001");
        assertThat(result2.getId()).isEqualTo("equals-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        EqualsConditionData original = new EqualsConditionData("score", "100");
        original.setId("round-trip-equals");

        EqualsCondition bo = mapper.mapToBO(original);
        EqualsConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getVariableName()).isEqualTo(original.getVariableName());
        assertThat(roundTrip.getValue()).isEqualTo(original.getValue());
    }
}
```

- [ ] **Step 2: Run the test — expect failure (class not found)**

```bash
cd server && mvn test -Dtest="EqualsConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error or `ClassNotFoundException` for `EqualsConditionMapper`.

- [ ] **Step 3: Create `EqualsConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.EqualsConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.EqualsCondition;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 20, description = "EqualsCondition mapper")
public class EqualsConditionMapper extends PreConditionMapper<EqualsConditionData, EqualsCondition> {

    public EqualsConditionMapper(MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
        aMapperSupporter.registerMapper(EqualsConditionData.class, EqualsCondition.class, this);
    }

    @Override
    public EqualsCondition mapToBO(EqualsConditionData data) {
        EqualsCondition result = new EqualsCondition(data.getVariableName(), data.getValue(),
                                                     getMapperSupporter().getVariableProvider());
        result.setId(data.getId());
        return result;
    }

    @Override
    public EqualsConditionData mapToDO(EqualsCondition condition) {
        EqualsConditionData result = new EqualsConditionData(condition.getVariableName(), condition.getValue());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="EqualsConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

- [ ] **Step 5: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/EqualsConditionMapperTest.java
git commit -m "feat: add EqualsConditionMapper with tests"
```

---

## Task 4: GreaterThanConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapperTest.java`

`GreaterThanConditionData` has mutable (non-final) fields — use no-arg constructor + setters. `GreaterThanCondition.value` is `Number`.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.server.condition.GreaterThanCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.support.VariableProvider;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GreaterThanConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private VariableProvider variableProvider;

    private GreaterThanConditionMapper mapper;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        when(mapperSupporter.getVariableProvider()).thenReturn(variableProvider);
        mapper = new GreaterThanConditionMapper(mapperSupporter);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts GreaterThanConditionData to GreaterThanCondition")
    void mapToBO_shouldConvertGreaterThanConditionDataToGreaterThanCondition() {
        GreaterThanConditionData data = new GreaterThanConditionData();
        data.setId("gt-001");
        data.setVariableName("score");
        data.setValue(50);

        GreaterThanCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("gt-001");
        assertThat(result.getVariableName()).isEqualTo("score");
        assertThat(result.getValue()).isEqualTo(50);
    }

    @Test
    @DisplayName("Test 2: mapToBO - passes VariableProvider from MapperSupporter to condition")
    void mapToBO_shouldPassVariableProviderToCondition() {
        GreaterThanConditionData data = new GreaterThanConditionData();
        data.setVariableName("lives");
        data.setValue(0);

        GreaterThanCondition result = mapper.mapToBO(data);

        assertThat(result.getVariableProvider()).isEqualTo(variableProvider);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts GreaterThanCondition to GreaterThanConditionData")
    void mapToDO_shouldConvertGreaterThanConditionToGreaterThanConditionData() {
        GreaterThanCondition condition = new GreaterThanCondition("level", 10, variableProvider);
        condition.setId("gt-002");

        GreaterThanConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("gt-002");
        assertThat(result.getVariableName()).isEqualTo("level");
        assertThat(result.getValue()).isEqualTo(10);
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        GreaterThanCondition condition1 = new GreaterThanCondition("x", 5, variableProvider);
        condition1.setId("gt-id-001");

        GreaterThanCondition condition2 = new GreaterThanCondition("x", 5, variableProvider);
        condition2.setId("gt-id-002");

        GreaterThanConditionData result1 = mapper.mapToDO(condition1);
        GreaterThanConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("gt-id-001");
        assertThat(result2.getId()).isEqualTo("gt-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        GreaterThanConditionData original = new GreaterThanConditionData();
        original.setId("round-trip-gt");
        original.setVariableName("score");
        original.setValue(50);

        GreaterThanCondition bo = mapper.mapToBO(original);
        GreaterThanConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getVariableName()).isEqualTo(original.getVariableName());
        assertThat(roundTrip.getValue()).isEqualTo(original.getValue());
    }
}
```

- [ ] **Step 2: Run the test — expect failure**

```bash
cd server && mvn test -Dtest="GreaterThanConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error for `GreaterThanConditionMapper`.

- [ ] **Step 3: Create `GreaterThanConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.GreaterThanConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.GreaterThanCondition;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 20, description = "GreaterThanCondition mapper")
public class GreaterThanConditionMapper extends PreConditionMapper<GreaterThanConditionData, GreaterThanCondition> {

    public GreaterThanConditionMapper(MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
        aMapperSupporter.registerMapper(GreaterThanConditionData.class, GreaterThanCondition.class, this);
    }

    @Override
    public GreaterThanCondition mapToBO(GreaterThanConditionData data) {
        GreaterThanCondition result = new GreaterThanCondition(data.getVariableName(), data.getValue(),
                                                               getMapperSupporter().getVariableProvider());
        result.setId(data.getId());
        return result;
    }

    @Override
    public GreaterThanConditionData mapToDO(GreaterThanCondition condition) {
        GreaterThanConditionData result = new GreaterThanConditionData();
        result.setVariableName(condition.getVariableName());
        result.setValue(condition.getValue());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="GreaterThanConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

- [ ] **Step 5: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/GreaterThanConditionMapperTest.java
git commit -m "feat: add GreaterThanConditionMapper with tests"
```

---

## Task 5: LessThanConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapperTest.java`

Identical structure to `GreaterThanConditionMapper`. `LessThanConditionData` fields are mutable.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.server.condition.LessThanCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.support.VariableProvider;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LessThanConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private VariableProvider variableProvider;

    private LessThanConditionMapper mapper;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        when(mapperSupporter.getVariableProvider()).thenReturn(variableProvider);
        mapper = new LessThanConditionMapper(mapperSupporter);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts LessThanConditionData to LessThanCondition")
    void mapToBO_shouldConvertLessThanConditionDataToLessThanCondition() {
        LessThanConditionData data = new LessThanConditionData();
        data.setId("lt-001");
        data.setVariableName("health");
        data.setValue(10);

        LessThanCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("lt-001");
        assertThat(result.getVariableName()).isEqualTo("health");
        assertThat(result.getValue()).isEqualTo(10);
    }

    @Test
    @DisplayName("Test 2: mapToBO - passes VariableProvider from MapperSupporter to condition")
    void mapToBO_shouldPassVariableProviderToCondition() {
        LessThanConditionData data = new LessThanConditionData();
        data.setVariableName("lives");
        data.setValue(3);

        LessThanCondition result = mapper.mapToBO(data);

        assertThat(result.getVariableProvider()).isEqualTo(variableProvider);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts LessThanCondition to LessThanConditionData")
    void mapToDO_shouldConvertLessThanConditionToLessThanConditionData() {
        LessThanCondition condition = new LessThanCondition("energy", 5, variableProvider);
        condition.setId("lt-002");

        LessThanConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("lt-002");
        assertThat(result.getVariableName()).isEqualTo("energy");
        assertThat(result.getValue()).isEqualTo(5);
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        LessThanCondition condition1 = new LessThanCondition("x", 5, variableProvider);
        condition1.setId("lt-id-001");

        LessThanCondition condition2 = new LessThanCondition("x", 5, variableProvider);
        condition2.setId("lt-id-002");

        LessThanConditionData result1 = mapper.mapToDO(condition1);
        LessThanConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("lt-id-001");
        assertThat(result2.getId()).isEqualTo("lt-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        LessThanConditionData original = new LessThanConditionData();
        original.setId("round-trip-lt");
        original.setVariableName("health");
        original.setValue(10);

        LessThanCondition bo = mapper.mapToBO(original);
        LessThanConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getVariableName()).isEqualTo(original.getVariableName());
        assertThat(roundTrip.getValue()).isEqualTo(original.getValue());
    }
}
```

- [ ] **Step 2: Run the test — expect failure**

```bash
cd server && mvn test -Dtest="LessThanConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error for `LessThanConditionMapper`.

- [ ] **Step 3: Create `LessThanConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.model.condition.LessThanConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.LessThanCondition;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 20, description = "LessThanCondition mapper")
public class LessThanConditionMapper extends PreConditionMapper<LessThanConditionData, LessThanCondition> {

    public LessThanConditionMapper(MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
        aMapperSupporter.registerMapper(LessThanConditionData.class, LessThanCondition.class, this);
    }

    @Override
    public LessThanCondition mapToBO(LessThanConditionData data) {
        LessThanCondition result = new LessThanCondition(data.getVariableName(), data.getValue(),
                                                         getMapperSupporter().getVariableProvider());
        result.setId(data.getId());
        return result;
    }

    @Override
    public LessThanConditionData mapToDO(LessThanCondition condition) {
        LessThanConditionData result = new LessThanConditionData();
        result.setVariableName(condition.getVariableName());
        result.setValue(condition.getValue());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="LessThanConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

- [ ] **Step 5: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/LessThanConditionMapperTest.java
git commit -m "feat: add LessThanConditionMapper with tests"
```

---

## Task 6: SameConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/SameConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/SameConditionMapperTest.java`

`SameConditionData` has mutable fields `variableNameOne` and `variableNameTwo`. `SameCondition` takes two variable name strings and a `VariableProvider`.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/SameConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.server.condition.SameCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.support.VariableProvider;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SameConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private VariableProvider variableProvider;

    private SameConditionMapper mapper;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        when(mapperSupporter.getVariableProvider()).thenReturn(variableProvider);
        mapper = new SameConditionMapper(mapperSupporter);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts SameConditionData to SameCondition")
    void mapToBO_shouldConvertSameConditionDataToSameCondition() {
        SameConditionData data = new SameConditionData();
        data.setId("same-001");
        data.setFirstVariableName("colour");
        data.setSecondVariableName("targetColour");

        SameCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("same-001");
        assertThat(result.getVariableNameOne()).isEqualTo("colour");
        assertThat(result.getVariableNameTwo()).isEqualTo("targetColour");
    }

    @Test
    @DisplayName("Test 2: mapToBO - passes VariableProvider from MapperSupporter to condition")
    void mapToBO_shouldPassVariableProviderToCondition() {
        SameConditionData data = new SameConditionData();
        data.setFirstVariableName("a");
        data.setSecondVariableName("b");

        SameCondition result = mapper.mapToBO(data);

        assertThat(result.getVariableProvider()).isEqualTo(variableProvider);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts SameCondition to SameConditionData")
    void mapToDO_shouldConvertSameConditionToSameConditionData() {
        SameCondition condition = new SameCondition("colourA", "colourB", variableProvider);
        condition.setId("same-002");

        SameConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("same-002");
        assertThat(result.getFirstVariableName()).isEqualTo("colourA");
        assertThat(result.getSecondVariableName()).isEqualTo("colourB");
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        SameCondition condition1 = new SameCondition("x", "y", variableProvider);
        condition1.setId("same-id-001");

        SameCondition condition2 = new SameCondition("x", "y", variableProvider);
        condition2.setId("same-id-002");

        SameConditionData result1 = mapper.mapToDO(condition1);
        SameConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("same-id-001");
        assertThat(result2.getId()).isEqualTo("same-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        SameConditionData original = new SameConditionData();
        original.setId("round-trip-same");
        original.setFirstVariableName("colour");
        original.setSecondVariableName("targetColour");

        SameCondition bo = mapper.mapToBO(original);
        SameConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getFirstVariableName()).isEqualTo(original.getFirstVariableName());
        assertThat(roundTrip.getSecondVariableName()).isEqualTo(original.getSecondVariableName());
    }
}
```

- [ ] **Step 2: Run the test — expect failure**

```bash
cd server && mvn test -Dtest="SameConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error for `SameConditionMapper`.

- [ ] **Step 3: Create `SameConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/SameConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.SameConditionData;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.SameCondition;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 20, description = "SameCondition mapper")
public class SameConditionMapper extends PreConditionMapper<SameConditionData, SameCondition> {

    public SameConditionMapper(MapperSupporter aMapperSupporter) {
        super(aMapperSupporter);
        aMapperSupporter.registerMapper(SameConditionData.class, SameCondition.class, this);
    }

    @Override
    public SameCondition mapToBO(SameConditionData data) {
        SameCondition result = new SameCondition(data.getFirstVariableName(), data.getSecondVariableName(),
                                                 getMapperSupporter().getVariableProvider());
        result.setId(data.getId());
        return result;
    }

    @Override
    public SameConditionData mapToDO(SameCondition condition) {
        SameConditionData result = new SameConditionData();
        result.setFirstVariableName(condition.getVariableNameOne());
        result.setSecondVariableName(condition.getVariableNameTwo());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="SameConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

- [ ] **Step 5: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/SameConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/SameConditionMapperTest.java
git commit -m "feat: add SameConditionMapper with tests"
```

---

## Task 7: WornConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/WornConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/WornConditionMapperTest.java`

`WornConditionData.thingId` is a String. `WornCondition` takes `Wearable`. `Item` implements `Wearable`, so `allItems().get(thingId)` returns an `Item` that can be passed directly. For `mapToDO`, `condition.getThing()` returns `Wearable`; cast to `Item` (which it always is in practice) to call `getId()`.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/WornConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.condition.WornCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WornConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private AdventureConfig adventureConfig;

    @Mock
    private Item mockItem;

    private WornConditionMapper mapper;
    private Map<String, Item> allItemsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new WornConditionMapper(mapperSupporter, adventureConfig);

        allItemsMap = new HashMap<>();
        when(adventureConfig.allItems()).thenReturn(allItemsMap);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts WornConditionData to WornCondition")
    void mapToBO_shouldConvertWornConditionDataToWornCondition() {
        WornConditionData data = new WornConditionData();
        data.setId("worn-001");
        data.setThingId("magic-ring");

        when(mockItem.getId()).thenReturn("magic-ring");
        allItemsMap.put("magic-ring", mockItem);

        WornCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("worn-001");
        assertThat(result.getThing()).isEqualTo(mockItem);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves item from AdventureConfig")
    void mapToBO_shouldResolveItemFromAdventureConfig() {
        WornConditionData data = new WornConditionData();
        data.setThingId("golden-crown");

        Item goldenCrown = org.mockito.Mockito.mock(Item.class);
        when(goldenCrown.getId()).thenReturn("golden-crown");
        allItemsMap.put("golden-crown", goldenCrown);

        WornCondition result = mapper.mapToBO(data);

        assertThat(result.getThing()).isEqualTo(goldenCrown);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts WornCondition to WornConditionData")
    void mapToDO_shouldConvertWornConditionToWornConditionData() {
        when(mockItem.getId()).thenReturn("silver-gloves");
        WornCondition condition = new WornCondition(mockItem);
        condition.setId("worn-002");

        WornConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("worn-002");
        assertThat(result.getThingId()).isEqualTo("silver-gloves");
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        when(mockItem.getId()).thenReturn("ring-123");

        WornCondition condition1 = new WornCondition(mockItem);
        condition1.setId("worn-id-001");

        WornCondition condition2 = new WornCondition(mockItem);
        condition2.setId("worn-id-002");

        WornConditionData result1 = mapper.mapToDO(condition1);
        WornConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("worn-id-001");
        assertThat(result2.getId()).isEqualTo("worn-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        WornConditionData original = new WornConditionData();
        original.setId("round-trip-worn");
        original.setThingId("crystal-bracelet");

        Item crystalBracelet = org.mockito.Mockito.mock(Item.class);
        when(crystalBracelet.getId()).thenReturn("crystal-bracelet");
        allItemsMap.put("crystal-bracelet", crystalBracelet);

        WornCondition bo = mapper.mapToBO(original);
        WornConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getThingId()).isEqualTo(original.getThingId());
    }
}
```

- [ ] **Step 2: Run the test — expect failure**

```bash
cd server && mvn test -Dtest="WornConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error for `WornConditionMapper`.

- [ ] **Step 3: Create `WornConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/WornConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.WornConditionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.WornCondition;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 20, description = "WornCondition mapper")
public class WornConditionMapper extends PreConditionMapper<WornConditionData, WornCondition> {

    private final AdventureConfig adventureConfig;

    public WornConditionMapper(MapperSupporter aMapperSupporter, @Lazy AdventureConfig anAdventureConfig) {
        super(aMapperSupporter);
        adventureConfig = anAdventureConfig;
        aMapperSupporter.registerMapper(WornConditionData.class, WornCondition.class, this);
    }

    @Override
    public WornCondition mapToBO(WornConditionData data) {
        final Item item = adventureConfig.allItems().get(data.getThingId());
        WornCondition result = new WornCondition(item);
        result.setId(data.getId());
        return result;
    }

    @Override
    public WornConditionData mapToDO(WornCondition condition) {
        WornConditionData result = new WornConditionData();
        result.setThingId(((Item) condition.getThing()).getId());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="WornConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

- [ ] **Step 5: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/WornConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/WornConditionMapperTest.java
git commit -m "feat: add WornConditionMapper with tests"
```

---

## Task 8: PlayerAtConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapperTest.java`

`PlayerAtConditionData.locationId` is a String. `PlayerAtCondition` takes `Location` and `GameContext`. Resolve location from `adventureConfig.allLocations()`.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.condition.PlayerAtCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.MapperSupporter;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PlayerAtConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private AdventureConfig adventureConfig;

    @Mock
    private GameContext gameContext;

    @Mock
    private Location mockLocation;

    private PlayerAtConditionMapper mapper;
    private Map<String, Location> allLocationsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new PlayerAtConditionMapper(mapperSupporter, adventureConfig, gameContext);

        allLocationsMap = new HashMap<>();
        when(adventureConfig.allLocations()).thenReturn(allLocationsMap);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts PlayerAtConditionData to PlayerAtCondition")
    void mapToBO_shouldConvertPlayerAtConditionDataToPlayerAtCondition() {
        PlayerAtConditionData data = new PlayerAtConditionData();
        data.setId("playerAt-001");
        data.setLocationId("forest-clearing");

        when(mockLocation.getId()).thenReturn("forest-clearing");
        allLocationsMap.put("forest-clearing", mockLocation);

        PlayerAtCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("playerAt-001");
        assertThat(result.getLocation()).isEqualTo(mockLocation);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves location from AdventureConfig")
    void mapToBO_shouldResolveLocationFromAdventureConfig() {
        PlayerAtConditionData data = new PlayerAtConditionData();
        data.setLocationId("dark-cave");

        Location darkCave = org.mockito.Mockito.mock(Location.class);
        when(darkCave.getId()).thenReturn("dark-cave");
        allLocationsMap.put("dark-cave", darkCave);

        PlayerAtCondition result = mapper.mapToBO(data);

        assertThat(result.getLocation()).isEqualTo(darkCave);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts PlayerAtCondition to PlayerAtConditionData")
    void mapToDO_shouldConvertPlayerAtConditionToPlayerAtConditionData() {
        when(mockLocation.getId()).thenReturn("town-square");
        PlayerAtCondition condition = new PlayerAtCondition(mockLocation, gameContext);
        condition.setId("playerAt-002");

        PlayerAtConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("playerAt-002");
        assertThat(result.getLocationId()).isEqualTo("town-square");
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        when(mockLocation.getId()).thenReturn("loc-123");

        PlayerAtCondition condition1 = new PlayerAtCondition(mockLocation, gameContext);
        condition1.setId("playerAt-id-001");

        PlayerAtCondition condition2 = new PlayerAtCondition(mockLocation, gameContext);
        condition2.setId("playerAt-id-002");

        PlayerAtConditionData result1 = mapper.mapToDO(condition1);
        PlayerAtConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("playerAt-id-001");
        assertThat(result2.getId()).isEqualTo("playerAt-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        PlayerAtConditionData original = new PlayerAtConditionData();
        original.setId("round-trip-playerAt");
        original.setLocationId("ancient-ruins");

        Location ancientRuins = org.mockito.Mockito.mock(Location.class);
        when(ancientRuins.getId()).thenReturn("ancient-ruins");
        allLocationsMap.put("ancient-ruins", ancientRuins);

        PlayerAtCondition bo = mapper.mapToBO(original);
        PlayerAtConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getLocationId()).isEqualTo(original.getLocationId());
    }
}
```

- [ ] **Step 2: Run the test — expect failure**

```bash
cd server && mvn test -Dtest="PlayerAtConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error for `PlayerAtConditionMapper`.

- [ ] **Step 3: Create `PlayerAtConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.PlayerAtConditionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.PlayerAtCondition;
import com.pdg.adventure.server.engine.GameContext;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.MapperSupporter;

@Service
@AutoRegisterMapper(priority = 20, description = "PlayerAtCondition mapper")
public class PlayerAtConditionMapper extends PreConditionMapper<PlayerAtConditionData, PlayerAtCondition> {

    private final AdventureConfig adventureConfig;
    private final GameContext gameContext;

    public PlayerAtConditionMapper(MapperSupporter aMapperSupporter, @Lazy AdventureConfig anAdventureConfig,
                                   GameContext aGameContext) {
        super(aMapperSupporter);
        adventureConfig = anAdventureConfig;
        gameContext = aGameContext;
        aMapperSupporter.registerMapper(PlayerAtConditionData.class, PlayerAtCondition.class, this);
    }

    @Override
    public PlayerAtCondition mapToBO(PlayerAtConditionData data) {
        final Location location = adventureConfig.allLocations().get(data.getLocationId());
        PlayerAtCondition result = new PlayerAtCondition(location, gameContext);
        result.setId(data.getId());
        return result;
    }

    @Override
    public PlayerAtConditionData mapToDO(PlayerAtCondition condition) {
        PlayerAtConditionData result = new PlayerAtConditionData();
        result.setLocationId(condition.getLocation().getId());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="PlayerAtConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

- [ ] **Step 5: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/PlayerAtConditionMapperTest.java
git commit -m "feat: add PlayerAtConditionMapper with tests"
```

---

## Task 9: ItemAtConditionMapper

**Files:**
- Create: `server/src/main/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapper.java`
- Create: `server/src/test/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapperTest.java`

`ItemAtConditionData` has `locationId` and `thingId`. `ItemAtCondition(Item thing, Location location)` — note argument order: item first, then location. No `GameContext` needed. Resolve both from `AdventureConfig`.

- [ ] **Step 1: Write the failing test**

`server/src/test/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapperTest.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.condition.ItemAtCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ItemAtConditionMapperTest {

    @Mock
    private MapperSupporter mapperSupporter;

    @Mock
    private AdventureConfig adventureConfig;

    @Mock
    private Item mockItem;

    @Mock
    private Location mockLocation;

    private ItemAtConditionMapper mapper;
    private Map<String, Item> allItemsMap;
    private Map<String, Location> allLocationsMap;

    @BeforeEach
    void setUp() {
        doNothing().when(mapperSupporter).registerMapper(any(), any(), any());
        mapper = new ItemAtConditionMapper(mapperSupporter, adventureConfig);

        allItemsMap = new HashMap<>();
        allLocationsMap = new HashMap<>();
        when(adventureConfig.allItems()).thenReturn(allItemsMap);
        when(adventureConfig.allLocations()).thenReturn(allLocationsMap);
    }

    @Test
    @DisplayName("Test 1: mapToBO - converts ItemAtConditionData to ItemAtCondition")
    void mapToBO_shouldConvertItemAtConditionDataToItemAtCondition() {
        ItemAtConditionData data = new ItemAtConditionData();
        data.setId("itemAt-001");
        data.setThingId("golden-key");
        data.setLocationId("treasure-room");

        when(mockItem.getId()).thenReturn("golden-key");
        when(mockLocation.getId()).thenReturn("treasure-room");
        allItemsMap.put("golden-key", mockItem);
        allLocationsMap.put("treasure-room", mockLocation);

        ItemAtCondition result = mapper.mapToBO(data);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("itemAt-001");
        assertThat(result.getThing()).isEqualTo(mockItem);
        assertThat(result.getLocation()).isEqualTo(mockLocation);
    }

    @Test
    @DisplayName("Test 2: mapToBO - resolves both item and location from AdventureConfig")
    void mapToBO_shouldResolveBothItemAndLocationFromAdventureConfig() {
        ItemAtConditionData data = new ItemAtConditionData();
        data.setThingId("silver-sword");
        data.setLocationId("armoury");

        Item silverSword = org.mockito.Mockito.mock(Item.class);
        Location armoury = org.mockito.Mockito.mock(Location.class);
        allItemsMap.put("silver-sword", silverSword);
        allLocationsMap.put("armoury", armoury);

        ItemAtCondition result = mapper.mapToBO(data);

        assertThat(result.getThing()).isEqualTo(silverSword);
        assertThat(result.getLocation()).isEqualTo(armoury);
    }

    @Test
    @DisplayName("Test 3: mapToDO - converts ItemAtCondition to ItemAtConditionData")
    void mapToDO_shouldConvertItemAtConditionToItemAtConditionData() {
        when(mockItem.getId()).thenReturn("old-lamp");
        when(mockLocation.getId()).thenReturn("cave-entrance");
        ItemAtCondition condition = new ItemAtCondition(mockItem, mockLocation);
        condition.setId("itemAt-002");

        ItemAtConditionData result = mapper.mapToDO(condition);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("itemAt-002");
        assertThat(result.getThingId()).isEqualTo("old-lamp");
        assertThat(result.getLocationId()).isEqualTo("cave-entrance");
    }

    @Test
    @DisplayName("Test 4: mapToDO - preserves ID during conversion")
    void mapToDO_shouldPreserveIdDuringConversion() {
        when(mockItem.getId()).thenReturn("item-123");
        when(mockLocation.getId()).thenReturn("loc-123");

        ItemAtCondition condition1 = new ItemAtCondition(mockItem, mockLocation);
        condition1.setId("itemAt-id-001");

        ItemAtCondition condition2 = new ItemAtCondition(mockItem, mockLocation);
        condition2.setId("itemAt-id-002");

        ItemAtConditionData result1 = mapper.mapToDO(condition1);
        ItemAtConditionData result2 = mapper.mapToDO(condition2);

        assertThat(result1.getId()).isEqualTo("itemAt-id-001");
        assertThat(result2.getId()).isEqualTo("itemAt-id-002");
        assertThat(result1.getId()).isNotEqualTo(result2.getId());
    }

    @Test
    @DisplayName("Test 5: Round-trip mapping - data → BO → data preserves information")
    void roundTripMapping_shouldPreserveInformation() {
        ItemAtConditionData original = new ItemAtConditionData();
        original.setId("round-trip-itemAt");
        original.setThingId("ruby-gem");
        original.setLocationId("hidden-vault");

        Item rubyGem = org.mockito.Mockito.mock(Item.class);
        Location hiddenVault = org.mockito.Mockito.mock(Location.class);
        when(rubyGem.getId()).thenReturn("ruby-gem");
        when(hiddenVault.getId()).thenReturn("hidden-vault");
        allItemsMap.put("ruby-gem", rubyGem);
        allLocationsMap.put("hidden-vault", hiddenVault);

        ItemAtCondition bo = mapper.mapToBO(original);
        ItemAtConditionData roundTrip = mapper.mapToDO(bo);

        assertThat(roundTrip.getId()).isEqualTo(original.getId());
        assertThat(roundTrip.getThingId()).isEqualTo(original.getThingId());
        assertThat(roundTrip.getLocationId()).isEqualTo(original.getLocationId());
    }
}
```

- [ ] **Step 2: Run the test — expect failure**

```bash
cd server && mvn test -Dtest="ItemAtConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: compilation error for `ItemAtConditionMapper`.

- [ ] **Step 3: Create `ItemAtConditionMapper`**

`server/src/main/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapper.java`:

```java
package com.pdg.adventure.server.mapper.condition;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.pdg.adventure.model.condition.ItemAtConditionData;
import com.pdg.adventure.server.AdventureConfig;
import com.pdg.adventure.server.annotation.AutoRegisterMapper;
import com.pdg.adventure.server.condition.ItemAtCondition;
import com.pdg.adventure.server.location.Location;
import com.pdg.adventure.server.support.MapperSupporter;
import com.pdg.adventure.server.tangible.Item;

@Service
@AutoRegisterMapper(priority = 20, description = "ItemAtCondition mapper")
public class ItemAtConditionMapper extends PreConditionMapper<ItemAtConditionData, ItemAtCondition> {

    private final AdventureConfig adventureConfig;

    public ItemAtConditionMapper(MapperSupporter aMapperSupporter, @Lazy AdventureConfig anAdventureConfig) {
        super(aMapperSupporter);
        adventureConfig = anAdventureConfig;
        aMapperSupporter.registerMapper(ItemAtConditionData.class, ItemAtCondition.class, this);
    }

    @Override
    public ItemAtCondition mapToBO(ItemAtConditionData data) {
        final Item item = adventureConfig.allItems().get(data.getThingId());
        final Location location = adventureConfig.allLocations().get(data.getLocationId());
        ItemAtCondition result = new ItemAtCondition(item, location);
        result.setId(data.getId());
        return result;
    }

    @Override
    public ItemAtConditionData mapToDO(ItemAtCondition condition) {
        ItemAtConditionData result = new ItemAtConditionData();
        result.setThingId(condition.getThing().getId());
        result.setLocationId(condition.getLocation().getId());
        result.setId(condition.getId());
        return result;
    }
}
```

- [ ] **Step 4: Run the test — expect all 5 to pass**

```bash
cd server && mvn test -Dtest="ItemAtConditionMapperTest" -DfailIfNoTests=false 2>&1 | tail -10
```

Expected: `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`

---

- [ ] **Step 5: Run the full test suite**

```bash
cd server && mvn test "-Dexclude=**/storage/**Test.java" 2>&1 | tail -30
```

Expected: all existing tests still pass plus the new condition mapper tests.

- [ ] **Step 6: Commit**

```bash
cd server && git add \
  src/main/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapper.java \
  src/test/java/com/pdg/adventure/server/mapper/condition/ItemAtConditionMapperTest.java
git commit -m "feat: add ItemAtConditionMapper with tests"
```
