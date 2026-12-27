package com.pdg.adventure.view.item;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.browserless.ViewPackages;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.di.DefaultInstantiator;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.di.InstantiatorFactory;
import com.vaadin.flow.server.VaadinService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.ItemContainerData;
import com.pdg.adventure.model.ItemData;
import com.pdg.adventure.model.LocationData;
import com.pdg.adventure.model.VocabularyData;
import com.pdg.adventure.security.model.UserData;
import com.pdg.adventure.server.security.service.AdventureAccessService;
import com.pdg.adventure.server.storage.service.AdventureService;
import com.pdg.adventure.server.testhelper.TestSupporter;
import com.pdg.adventure.view.about.AboutView;
import com.pdg.adventure.view.author.AuthorDashboardView;
import com.pdg.adventure.view.login.LogoutView;
import com.pdg.adventure.view.player.PlayerLibraryView;

/**
 * What the header says, with real navigation: while an item is edited, the item and the place it is in; above a list
 * of items, the location or the item that holds them.
 */
@ViewPackages(classes = {ItemEditorView.class,
        AboutView.class, AuthorDashboardView.class, PlayerLibraryView.class, LogoutView.class}) // the drawer's links
class ItemEditorHeaderTest extends BrowserlessTest {

    private static final String ITEMS_PATH = "author/adventures/adventure-1/items";

    private static final AdventureAccessService ACCESS_SERVICE = mock(AdventureAccessService.class);

    private AdventureData adventure;
    private VocabularyData vocabulary;

    /** Creates the views, which want their services in the constructor. */
    public static class ViewFactory implements InstantiatorFactory {
        @Override
        public Instantiator createInstantitor(VaadinService aService) {
            return new DefaultInstantiator(aService) {
                @Override
                public <T> T getOrCreate(Class<T> aType) {
                    AdventureService adventureService = mock(AdventureService.class);
                    if (aType == ItemEditorView.class) {
                        return aType.cast(new ItemEditorView(adventureService, ACCESS_SERVICE));
                    }
                    if (aType == ItemContentsMenuView.class) {
                        return aType.cast(new ItemContentsMenuView(adventureService, ACCESS_SERVICE));
                    }
                    if (aType == ItemsMenuView.class) {
                        return aType.cast(new ItemsMenuView(adventureService, ACCESS_SERVICE));
                    }
                    if (aType == AllItemsMenuView.class) {
                        return aType.cast(new AllItemsMenuView(adventureService, ACCESS_SERVICE));
                    }
                    return super.getOrCreate(aType);
                }
            };
        }
    }

    @Override
    protected Set<Class<?>> lookupServices() {
        return Set.of(ViewFactory.class);
    }

    @BeforeEach
    void setUp() {
        vocabulary = new VocabularyData();
        ItemContainerData chest = new ItemContainerData("chest");
        item("chest", "an old chest").copyAttributesTo(chest);
        chest.getItems().add(item("coin", "a gold coin"));
        LocationData hall = TestSupporter.createLocation("hall", chest, item("lamp", "a brass lamp"));
        hall.getDescriptionData().setShortDescription("the great hall");
        adventure = TestSupporter.createAdventure("adventure-1", vocabulary, hall);
        adventure.getPlayerPocket().getItems().add(item("watch", "a watch"));
        TestSupporter.addUnplaced(adventure, item("ghost", "a pale ghost"));

        UserData user = TestSupporter.createUser("test-author");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        when(ACCESS_SERVICE.findEditableAdventureById(eq("adventure-1"), any(UserData.class)))
                .thenReturn(Optional.of(adventure));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private ItemData item(String aNoun, String aShortDescription) {
        ItemData item = TestSupporter.createItem(aNoun, aNoun, vocabulary);
        item.getDescriptionData().setShortDescription(aShortDescription);
        return item;
    }

    private String header() {
        return find(H2.class).all().getFirst().getText();
    }

    private void openRow(int aRow) {
        test(find(Grid.class).single()).doubleClickRow(aRow);
    }

    @Test
    void openedFromTheContentsOfAnItem_namesThatItem() {
        UI.getCurrent().navigate(ITEMS_PATH + "/chest/edit");
        test(find(Button.class).withText("Contents").single()).click();
        openRow(0);

        assertThat(header()).isEqualTo("Edit Item: a gold coin (in Item an old chest)");
    }

    @Test
    void openedFromTheItemsOfALocation_namesTheLocation() {
        UI.getCurrent().navigate("author/adventures/adventure-1/locations/hall/items");
        openRow(1);

        assertThat(header()).isEqualTo("Edit Item: a brass lamp (in Location the great hall)");
    }

    @Test
    void anItemThatIsNotPlaced_saysSo() {
        UI.getCurrent().navigate(ITEMS_PATH + "/ghost/edit");

        assertThat(header()).isEqualTo("Edit Item: a pale ghost (Not placed)");
    }

    @Test
    void anItemThePlayerStartsWith_isInThePocket() {
        UI.getCurrent().navigate(ITEMS_PATH + "/watch/edit");

        assertThat(header()).isEqualTo("Edit Item: a watch (in your pocket)");
    }

    @Test
    void openedFromAllItems_namesThePlaceToo() {
        UI.getCurrent().navigate(ITEMS_PATH);
        Grid<?> grid = find(Grid.class).single();
        for (int row = 0; row < test(grid).size(); row++) {
            if (((ItemRow) test(grid).getRow(row)).getId().equals("coin")) {
                openRow(row);
                break;
            }
        }

        assertThat(header()).isEqualTo("Edit Item: a gold coin (in Item an old chest)");
    }

    @Test
    void theItemsOfALocation_nameTheLocation() {
        UI.getCurrent().navigate("author/adventures/adventure-1/locations/hall/items");

        assertThat(header()).isEqualTo("Items of Location the great hall");
    }

    @Test
    void theContentsOfAnItem_nameTheItem() {
        UI.getCurrent().navigate(ITEMS_PATH + "/chest/edit");
        test(find(Button.class).withText("Contents").single()).click();

        assertThat(header()).isEqualTo("Contents of Item an old chest");
    }
}
