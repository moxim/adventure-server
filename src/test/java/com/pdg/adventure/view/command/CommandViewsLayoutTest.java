package com.pdg.adventure.view.command;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** The drawer stays the same from the list of commands to the editor, for locations and items alike. */
class CommandViewsLayoutTest {

    @ParameterizedTest
    @ValueSource(classes = {CommandsMenuView.class, CommandEditorView.class, OrdersMenuView.class, OrderEditorView.class})
    void everyRoute_hasTheLayoutOfTheCommands(Class<?> aView) {
        assertThat(aView.getAnnotation(Route.class).layout()).isEqualTo(CommandMainLayout.class);
        assertThat(Arrays.stream(aView.getAnnotationsByType(RouteAlias.class)).map(RouteAlias::layout))
                .allMatch(CommandMainLayout.class::equals);
    }
}
