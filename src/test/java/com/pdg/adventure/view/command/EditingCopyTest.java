package com.pdg.adventure.view.command;

import org.junit.jupiter.api.Test;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.TypeAliasTest;
import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.condition.CarriedConditionData;
import com.pdg.adventure.model.condition.NotConditionData;
import com.pdg.adventure.model.condition.PreConditionData;

/** {@link EditingCopy} copies field by field and skips final fields, so the data classes may hold only plain values. */
class EditingCopyTest {

    private static final class ActionWithUnsafeFields extends ActionData {
        private final String lost = "x";
        private List<String> shared = new ArrayList<>();
        private int plain;
    }

    @Test
    void everyActionAndCondition_canBeCopied() throws Exception {
        List<Class<?>> types = new ArrayList<>();
        types.addAll(TypeAliasTest.concreteSubclassesOf(ActionData.class, "com.pdg.adventure.model.action"));
        types.addAll(TypeAliasTest.concreteSubclassesOf(PreConditionData.class, "com.pdg.adventure.model.condition"));
        assertThat(types).contains(NotConditionData.class).hasSizeGreaterThan(50);

        Field negated = NotConditionData.class.getDeclaredField("preCondition"); // copied too, see below
        assertThat(types).allSatisfy(type -> assertThat(unsafeFieldsOf(type)).as(type.getSimpleName())
                                                                             .isSubsetOf(negated));
    }

    @Test
    void finalAndSharedFields_areFound() {
        assertThat(unsafeFieldsOf(ActionWithUnsafeFields.class)).extracting(Field::getName)
                                                                .containsExactlyInAnyOrder("lost", "shared");
    }

    @Test
    void theNegatedCondition_isCopiedToo() {
        CarriedConditionData carried = new CarriedConditionData();
        NotConditionData not = new NotConditionData();
        not.setPreCondition(carried);

        NotConditionData copy = EditingCopy.of(not);

        assertThat(copy).isNotSameAs(not);
        assertThat(copy.getId()).isEqualTo(not.getId());
        assertThat(copy.getPreCondition()).isNotSameAs(carried).isEqualTo(carried);
    }

    /** Final fields would be empty in the copy; anything that can be changed would be shared with the original. */
    private static List<Field> unsafeFieldsOf(Class<?> aType) {
        List<Field> unsafe = new ArrayList<>();
        ReflectionUtils.doWithFields(aType, unsafe::add, field -> {
            boolean isPlain = ClassUtils.isPrimitiveOrWrapper(field.getType()) || field.getType().isEnum()
                              || field.getType() == String.class || field.getType() == Instant.class;
            return !Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()
                   && (Modifier.isFinal(field.getModifiers()) || !isPlain);
        });
        return unsafe;
    }
}
