package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Locator;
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
    void listDetailsAreCollapsedAndNewItemsOpenInEditMode(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Sport");
        byTestId(page, "edit-toggle").click();

        assertThat(byTestId(page, "list-move")).isHidden();
        byTestId(page, "list-settings-toggle").click();
        assertThat(byTestId(page, "list-move")).isVisible();

        byTestId(page, "quick-add-input").fill("Klettern");
        byTestId(page, "quick-add-input").press("Enter");
        byTestId(page, "item-form-notes").fill("In der Boulderhalle");
        byTestId(page, "edit-done").click();
        assertThat(byTestId(page, "item-notes")).hasText("In der Boulderhalle");

        // Back on the list, edit mode is still on for the next item.
        byTestId(page, "back-button").click();
        assertThat(byTestId(page, "quick-add-input")).isVisible();
        assertThat(itemRow(page, "Klettern")).isVisible();
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void addingWithoutTitleCreatesItemWithSelectedDefaultTitle(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Ohne Titel");
        byTestId(page, "edit-toggle").click();

        byTestId(page, "quick-add-submit").click();
        assertThat(byTestId(page, "item-form-title")).hasValue("Neues Ziel");
        // The default title is selected, so typing replaces it.
        page.keyboard().type("Surfen lernen");
        assertThat(byTestId(page, "item-form-title")).hasValue("Surfen lernen");
        assertThat(byTestId(page, "save-status")).hasAttribute("data-status", "saved");

        byTestId(page, "back-button").click();
        assertThat(itemRow(page, "Surfen lernen")).isVisible();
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
    void tagFilterShowsOnlyMatchingItems(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Reiseziele");
        byTestId(page, "edit-toggle").click();
        addItemWithTag(page, "Japan", "Asien");
        addItemWithTag(page, "Vietnam", "Asien");
        addItemWithTag(page, "Island", "Europa");
        byTestId(page, "edit-done").click();

        tagFilter(page, "Asien").click();
        assertThat(byTestId(page, "item-title")).hasText(new String[] {"Japan", "Vietnam"});

        tagFilter(page, "Europa").click();
        assertThat(byTestId(page, "item-title")).hasText(new String[] {"Island"});

        byTestId(page, "tag-filter-all").click();
        assertThat(byTestId(page, "item-title")).hasText(new String[] {"Japan", "Vietnam", "Island"});
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void listCanBeMovedToAnotherSpace(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createSpace(page, "WG");
        createList(page, "Umzug");
        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Kisten packen");

        byTestId(page, "list-settings-toggle").click();
        byTestId(page, "list-move").click();
        // The personal space is the only other space, so it is preselected.
        byTestId(page, "move-list-submit").click();
        assertThat(byTestId(page, "move-list-submit")).isHidden();
        assertThat(byTestId(page, "list-title")).hasText("Umzug");
        assertThat(itemRow(page, "Kisten packen")).isVisible();

        page.navigate(BASE_URL + "/");
        assertThat(byTestId(page, "current-space-name")).not().hasText("WG");
        assertThat(byTestId(page, "list-row")).containsText("Umzug");
        byTestId(page, "space-switcher").click();
        spaceOption(page, "WG").click();
        assertThat(byTestId(page, "current-space-name")).hasText("WG");
        assertThat(byTestId(page, "list-row")).hasCount(0);
    }

    /** Adds an item with quick-add and gives it one tag on its item page (saved automatically). */
    private static void addItemWithTag(Page page, String title, String tag) {
        byTestId(page, "quick-add-input").fill(title);
        byTestId(page, "quick-add-input").press("Enter");
        assertThat(byTestId(page, "item-form-title")).hasValue(title);
        byTestId(page, "item-form-tags").fill(tag);
        byTestId(page, "item-form-tags").press("Enter");
        assertThat(byTestId(page, "save-status")).hasAttribute("data-status", "saved");
        byTestId(page, "back-button").click();
        assertThat(itemRow(page, title)).containsText(tag);
    }

    private static Locator tagFilter(Page page, String tag) {
        return page.locator("[data-testid=tag-filter][data-tag='" + tag + "']");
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
