package com.pdg.adventure.support;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import static org.assertj.core.api.Assertions.assertThat;

/** Does the work of {@link ExpectedLogErrors}. */
class ExpectedLogErrorsExtension implements BeforeEachCallback, AfterEachCallback {

    private static final ExtensionContext.Namespace NAMESPACE =
            ExtensionContext.Namespace.create(ExpectedLogErrorsExtension.class);

    @Override
    public void beforeEach(ExtensionContext aContext) {
        ExpectedLogErrors expected = aContext.getRequiredTestMethod().getAnnotation(ExpectedLogErrors.class);
        aContext.getStore(NAMESPACE).put(MutedErrors.class, new MutedErrors(expected.from(), expected.value()));
    }

    @Override
    public void afterEach(ExtensionContext aContext) {
        MutedErrors muted = aContext.getStore(NAMESPACE).remove(MutedErrors.class, MutedErrors.class);
        muted.close();
        if (aContext.getExecutionException().isEmpty()) {
            assertThat(muted.notLogged()).as("expected errors that were not logged").isEmpty();
        }
    }
}
