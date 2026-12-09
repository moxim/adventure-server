package com.pdg.adventure.view.variable;

import com.vaadin.flow.component.html.Image;

import com.pdg.adventure.view.component.AdventureAppLayout;

/**
 * Main layout for the variables view.
 * Provides consistent navigation and header like the other author views.
 */
public class VariablesMainLayout extends AdventureAppLayout {

    public VariablesMainLayout() {
        String appName = "Variables";
        Image appImage = new Image("icons/to-do-list.gif", appName);
        appImage.setMaxWidth("100px");
        createDrawer(appName, appImage);

        setPrimarySection(Section.NAVBAR);
    }
}
