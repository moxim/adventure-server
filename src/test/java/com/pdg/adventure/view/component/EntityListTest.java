package com.pdg.adventure.view.component;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.view.support.TrackedUsage;

class EntityListTest extends BrowserlessTest {

    record Note(String name, int uses) {
    }

    private record Use(String text) implements TrackedUsage {
        @Override
        public String getDisplayText() {
            return text;
        }
    }

    private final Note first = new Note("first", 0);
    private final Note second = new Note("Second Note", 2);
    private final List<Note> opened = new ArrayList<>();
    private final List<Note> deleted = new ArrayList<>();
    private Grid<Note> grid;
    private EntityList<Note> list;

    @BeforeEach
    void setUp() {
        grid = new Grid<>();
        grid.addColumn(Note::name).setHeader("Name");
        list = new EntityList<>(grid, "Find note", "Find notes by name",
                                (note, term) -> note.name().toLowerCase().contains(term));
        list.onOpen("Edit", opened::add);
        list.usages("note", Note::name, note -> {
            List<Use> uses = new ArrayList<>();
            for (int i = 0; i < note.uses(); i++) {
                uses.add(new Use("use " + i));
            }
            return uses;
        });
        list.onDelete(deleted::add);
        UI.getCurrent().add(new VerticalLayout(list.searchField(), grid));
        list.setItems(List.of(first, second));
    }

    @Test
    void theSearch_filtersByTheTrimmedLowerCaseTerm() {
        test(list.searchField()).setValue("  SECOND ");

        assertThat(test(grid).size()).isEqualTo(1);
        assertThat(test(grid).getCellText(0, 0)).isEqualTo("Second Note");
    }

    @Test
    void newItems_keepTheSearchAndClearTheSelection() {
        Button edit = new Button("Edit Note");
        list.enableWithSelection(edit);
        test(list.searchField()).setValue("note");
        test(grid).select(0);
        assertThat(edit.isEnabled()).isTrue();

        list.setItems(List.of(first, second, new Note("third note", 0)));

        assertThat(list.searchField().getValue()).isEqualTo("note");
        assertThat(test(grid).size()).isEqualTo(2);
        assertThat(list.selected()).isEmpty();
        assertThat(edit.isEnabled()).isFalse();
    }

    @Test
    void doubleClick_opensTheEntry() {
        test(grid).doubleClickRow(0);

        assertThat(opened).hasSize(1);
    }

    @Test
    void deletingAnUnusedEntry_asksFirst() {
        list.requestDelete(first);

        ConfirmDialog dialog = find(ConfirmDialog.class).single();
        assertThat(test(dialog).getHeader()).isEqualTo("Delete Note");
        assertThat(test(dialog).getText()).isEqualTo("Are you sure you want to delete note 'first'?");
        assertThat(deleted).isEmpty();

        test(dialog).confirm();

        assertThat(deleted).containsExactly(first);
    }

    @Test
    void deletingAUsedEntry_showsTheUsagesAndDeletesNothing() {
        list.requestDelete(second);

        ConfirmDialog dialog = find(ConfirmDialog.class).single();
        assertThat(test(dialog).getHeader()).isEqualTo("Note Usage: Second Note");
        test(dialog).confirm();
        assertThat(deleted).isEmpty();
    }

    @Test
    void aViewCanReactToABlockedDeleteItself() {
        List<String> reactions = new ArrayList<>();
        list.onBlockedDelete((note, count) -> reactions.add(note.name() + ":" + count));

        list.requestDelete(second);

        assertThat(reactions).containsExactly("Second Note:2");
        assertThat(find(ConfirmDialog.class).all()).isEmpty();
        assertThat(deleted).isEmpty();
    }
}
