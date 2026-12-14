package com.pdg.adventure.server.storage.mongo;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.persistence.autoconfigure.EntityScanner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.MongoManagedTypes;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.util.ClassUtils;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Registers every {@code @TypeAlias} class with the mapping context up front.
 * <p>
 * Actions and conditions are stored under short aliases ({@code action.Drop}, {@code condition.Not}). Spring Data
 * resolves an alias only for types the mapping context already knows; without this, a freshly started application
 * that reads before it writes cannot turn {@code "action.Drop"} back into a class. Boot's own bean registers only the
 * {@code @Document} classes; this one replaces it and adds the aliased ones.
 */
@Configuration(proxyBeanMethods = false)
public class MongoTypeAliasConfig {

    static final String MODEL_PACKAGE = "com.pdg.adventure.model";

    @Bean
    static MongoManagedTypes mongoManagedTypes(ApplicationContext anApplicationContext) throws ClassNotFoundException {
        Set<Class<?>> types = new LinkedHashSet<>(new EntityScanner(anApplicationContext).scan(Document.class));
        types.addAll(aliasedTypes());
        return MongoManagedTypes.fromIterable(types);
    }

    static Set<Class<?>> aliasedTypes() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(TypeAlias.class));
        Set<Class<?>> result = new LinkedHashSet<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(MODEL_PACKAGE)) {
            result.add(ClassUtils.resolveClassName(Objects.requireNonNull(candidate.getBeanClassName()), MongoTypeAliasConfig.class.getClassLoader()));
        }
        return result;
    }
}
