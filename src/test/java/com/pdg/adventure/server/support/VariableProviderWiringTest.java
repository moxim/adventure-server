package com.pdg.adventure.server.support;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards that {@link VariableProvider} stays a plain object: every run gets its own from
 * {@link com.pdg.adventure.server.engine.RunLoader}. A {@link VariableProvider} bean (for instance by
 * component-scanning the class) would be one instance shared across runs, and its writers and readers could end up
 * on different instances.
 */
class VariableProviderWiringTest {

    @Configuration
    @ComponentScan(basePackages = "com.pdg.adventure.server.support")
    static class ProbeConfig {
    }

    @Test
    void noVariableProviderBeanExists() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(ProbeConfig.class)) {
            assertThat(context.getBeanNamesForType(VariableProvider.class)).isEmpty();
        }
    }
}
