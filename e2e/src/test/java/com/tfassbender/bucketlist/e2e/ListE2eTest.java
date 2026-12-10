package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Page;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

class ListE2eTest extends E2eBase {

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void createListAddAndCheckOffItems(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Reisen");

        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Island", "Japan", "Neuseeland");
        itemRow(page, "Japan").getByTestId("item-checkbox").click();
        byTestId(page, "edit-done").click();

        assertThat(byTestId(page, "list-progress")).containsText("1");
        assertThat(byTestId(page, "list-progress")).containsText("3");
        // Done items move into the collapsed "done" section.
        assertThat(itemRow(page, "Japan")).isHidden();
        byTestId(page, "done-section-toggle").click();
        assertThat(itemRow(page, "Japan")).isVisible();

        // The list shows up on the home page after a reload (data is stored on the server).
        page.reload();
        assertThat(byTestId(page, "list-title")).hasText("Reisen");
        byTestId(page, "back-button").click();
        assertThat(byTestId(page, "list-row")).containsText("Reisen");
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void editItemDetails(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Erlebnisse");
        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Fallschirmspringen");
        byTestId(page, "edit-done").click();

        itemRow(page, "Fallschirmspringen").click();
        byTestId(page, "edit-toggle").click();
        byTestId(page, "item-form-notes").fill("Tandemsprung über dem Bodensee");
        byTestId(page, "item-form-link").fill("https://example.com/sprung");
        byTestId(page, "item-form-location").fill("Konstanz");
        byTestId(page, "edit-done").click();

        assertThat(byTestId(page, "item-notes")).hasText("Tandemsprung über dem Bodensee");
        assertThat(byTestId(page, "item-link")).hasAttribute("href", "https://example.com/sprung");
        page.reload();
        assertThat(byTestId(page, "item-notes")).hasText("Tandemsprung über dem Bodensee");
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void deleteItemAsksForConfirmation(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Essen");
        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Ramen", "Sushi");

        itemRow(page, "Ramen").getByTestId("item-delete").click();
        byTestId(page, "confirm-dialog-cancel").click();
        assertThat(itemRow(page, "Ramen")).isVisible();

        itemRow(page, "Ramen").getByTestId("item-delete").click();
        byTestId(page, "confirm-dialog-confirm").click();
        assertThat(itemRow(page, "Ramen")).isHidden();
        assertThat(itemRow(page, "Sushi")).isVisible();
    }
}
