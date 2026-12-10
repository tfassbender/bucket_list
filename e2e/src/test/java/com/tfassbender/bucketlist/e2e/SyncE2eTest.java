package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Page;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Autosave, check-off outside edit mode and conflicts between two users (doc/sync.md). */
class SyncE2eTest extends E2eBase {

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void itemsCanBeCheckedOffWithoutEditMode(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Abhaken");
        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Marathon laufen");
        byTestId(page, "edit-done").click();

        itemRow(page, "Marathon laufen").getByTestId("item-checkbox").click();

        assertThat(byTestId(page, "done-section-toggle")).isVisible();
        page.reload();
        assertThat(byTestId(page, "done-section-toggle")).isVisible();
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void itemChangesAreSavedWithoutPressingDone(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Autosave");
        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Tauchschein");
        byTestId(page, "edit-done").click();
        itemRow(page, "Tauchschein").getByTestId("item-link-row").click();

        byTestId(page, "edit-toggle").click();
        byTestId(page, "item-form-notes").fill("Am Roten Meer");
        assertThat(byTestId(page, "save-status")).hasAttribute("data-status", "saved");
        page.reload();

        assertThat(byTestId(page, "item-notes")).hasText("Am Roten Meer");
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void editingTheSameFieldAsSomeoneElseShowsTheConflictDialog(Viewport viewport) {
        Page tobias = newPage(viewport);
        registerAndOpenHome(tobias);
        createList(tobias, "Konflikt");
        byTestId(tobias, "edit-toggle").click();
        quickAdd(tobias, "Kanu fahren");
        byTestId(tobias, "edit-done").click();
        itemRow(tobias, "Kanu fahren").getByTestId("item-link-row").click();
        String itemUrl = tobias.url();
        // A second session of the same account stands in for a second person: the version check is the same.
        Page otherDevice = tobias.context().newPage();
        otherDevice.navigate(itemUrl);
        byTestId(otherDevice, "edit-toggle").click();

        byTestId(tobias, "edit-toggle").click();
        byTestId(tobias, "item-form-notes").fill("Auf der Mecklenburgischen Seenplatte");
        assertThat(byTestId(tobias, "save-status")).hasAttribute("data-status", "saved");

        byTestId(otherDevice, "item-form-notes").fill("Im Spreewald");
        byTestId(otherDevice, "conflict-keep-mine").click();
        assertThat(byTestId(otherDevice, "save-status")).hasAttribute("data-status", "saved");

        tobias.reload();
        assertThat(byTestId(tobias, "item-notes")).hasText("Im Spreewald");
    }
}
