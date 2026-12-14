package com.pdg.adventure.model;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.action.ActionData;
import com.pdg.adventure.model.condition.PreConditionData;

public class TypeAliasTest {

    public static List<Class<?>> concreteSubclassesOf(Class<?> aBase, String aBasePackage) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(aBase));
        List<Class<?>> result = new ArrayList<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(aBasePackage)) {
            Class<?> type = ClassUtils.resolveClassName(candidate.getBeanClassName(), null);
            if (!Modifier.isAbstract(type.getModifiers())) {
                result.add(type);
            }
        }
        result.sort(Comparator.comparing(Class::getSimpleName));
        return result;
    }

    private static List<Class<?>> actions() {
        return concreteSubclassesOf(ActionData.class, "com.pdg.adventure.model.action");
    }

    private static List<Class<?>> conditions() {
        return concreteSubclassesOf(PreConditionData.class, "com.pdg.adventure.model.condition");
    }

    @Test
    void everyActionHasItsAlias() {
        assertThat(actions()).hasSize(45).allSatisfy(type ->
                assertThat(aliasOf(type)).as(type.getSimpleName())
                                         .isEqualTo("action." + type.getSimpleName().replace("ActionData", "")));
    }

    @Test
    void everyConditionHasItsAlias() {
        assertThat(conditions()).hasSize(17).allSatisfy(type ->
                assertThat(aliasOf(type)).as(type.getSimpleName())
                                         .isEqualTo("condition." + type.getSimpleName().replace("ConditionData", "")));
    }

    @Test
    void aliasesAreUnique() {
        List<String> aliases = Stream.concat(actions().stream(), conditions().stream())
                                     .map(TypeAliasTest::aliasOf).toList();
        assertThat(aliases).doesNotHaveDuplicates();
    }

    private static String aliasOf(Class<?> aType) {
        TypeAlias alias = aType.getAnnotation(TypeAlias.class);
        return alias == null ? null : alias.value();
    }
}
