package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Page;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Space switcher, renaming and the leaving rules (owner hands over, last member deletes the space). */
class SpaceE2eTest extends E2eBase {

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void spaceCanBeRenamedAndSwitched(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createSpace(page, "Alter Name");

        openSpaceSettings(page);
        byTestId(page, "space-name-input").fill("Neuer Name");
        byTestId(page, "space-rename-submit").click();
        assertThat(byTestId(page, "space-rename-submit")).isDisabled();
        byTestId(page, "back-button").click();
        assertThat(byTestId(page, "current-space-name")).hasText("Neuer Name");

        // Switch to the personal space and back.
        byTestId(page, "space-switcher").click();
        assertThat(byTestId(page, "space-option")).hasCount(2);
        byTestId(page, "space-option").and(page.locator("[aria-current=false]")).click();
        assertThat(byTestId(page, "current-space-name")).not().hasText("Neuer Name");
        byTestId(page, "space-switcher").click();
        spaceOption(page, "Neuer Name").click();
        assertThat(byTestId(page, "current-space-name")).hasText("Neuer Name");
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void ownerHandsOverWhenLeavingAndLastMemberDeletesTheSpace(Viewport viewport) {
        Page tobias = newPage(viewport);
        registerAndOpenHome(tobias);
        createSpace(tobias, "Urlaub");
        createList(tobias, "Ziele");
        String listUrl = tobias.url();
        Page eva = registerAndJoin(viewport, createInviteLink(tobias), "Urlaub");

        // The owner has to pick the new owner (the only other member is preselected).
        openSpaceSettings(tobias);
        byTestId(tobias, "leave-space-button").click();
        assertThat(byTestId(tobias, "leave-new-owner")).isVisible();
        byTestId(tobias, "confirm-dialog-confirm").click();
        assertThat(byTestId(tobias, "current-space-name")).not().hasText("Urlaub");
        byTestId(tobias, "space-switcher").click();
        assertThat(spaceOption(tobias, "Urlaub")).hasCount(0);

        openSpaceSettings(eva);
        assertThat(byTestId(eva, "member-row")).hasCount(1);
        assertThat(byTestId(eva, "member-row")).hasAttribute("data-role", "OWNER");

        // As the last member, Eva deletes the space with its lists by leaving.
        byTestId(eva, "leave-space-button").click();
        assertThat(byTestId(eva, "leave-new-owner")).isHidden();
        byTestId(eva, "confirm-dialog-confirm").click();
        assertThat(byTestId(eva, "current-space-name")).not().hasText("Urlaub");
        byTestId(eva, "space-switcher").click();
        assertThat(spaceOption(eva, "Urlaub")).hasCount(0);

        eva.navigate(listUrl);
        assertThat(byTestId(eva, "list-title")).isHidden();
    }
}
