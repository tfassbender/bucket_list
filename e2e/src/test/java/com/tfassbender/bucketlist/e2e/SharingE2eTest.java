package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Page;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Two users in two browser contexts share a space through an invite link. */
class SharingE2eTest extends E2eBase {

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void invitedUserRegistersThroughTheLinkAndSeesTheSharedList(Viewport viewport) {
        Page tobias = newPage(viewport);
        registerAndOpenHome(tobias);
        createSpace(tobias, "Tobias & Eva");
        createList(tobias, "Gemeinsam");
        byTestId(tobias, "edit-toggle").click();
        quickAdd(tobias, "Polarlichter");
        byTestId(tobias, "edit-done").click();
        String inviteLink = createInviteLink(tobias);

        Page eva = newPage(viewport);
        eva.navigate(inviteLink);
        // Not logged in: login first, then register, and come back to the invite.
        byTestId(eva, "link-register").click();
        register(eva);
        assertThat(byTestId(eva, "invite-space-name")).containsText("Tobias & Eva");
        byTestId(eva, "invite-accept").click();

        assertThat(byTestId(eva, "current-space-name")).hasText("Tobias & Eva");
        byTestId(eva, "list-row").filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText("Gemeinsam")).click();
        assertThat(itemRow(eva, "Polarlichter")).isVisible();
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void changesOfTheOtherUserAppearAfterReturningToThePage(Viewport viewport) {
        Page tobias = newPage(viewport);
        registerAndOpenHome(tobias);
        createSpace(tobias, "Zusammen");
        createList(tobias, "Ideen");
        String listUrl = tobias.url();
        String inviteLink = createInviteLink(tobias);

        Page eva = newPage(viewport);
        eva.navigate(BASE_URL + "/register");
        register(eva);
        assertThat(byTestId(eva, "space-switcher")).isVisible();
        eva.navigate(inviteLink);
        byTestId(eva, "invite-accept").click();
        assertThat(byTestId(eva, "current-space-name")).hasText("Zusammen");

        eva.navigate(listUrl);
        byTestId(eva, "edit-toggle").click();
        quickAdd(eva, "Kochkurs");

        tobias.navigate(listUrl);
        assertThat(itemRow(tobias, "Kochkurs")).isVisible();
    }

    /** Opens the space settings of the current space and creates an invite link. */
    private static String createInviteLink(Page page) {
        page.navigate(BASE_URL + "/");
        byTestId(page, "space-switcher").click();
        byTestId(page, "space-settings-button").click();
        byTestId(page, "create-invite-button").click();
        assertThat(byTestId(page, "invite-link")).not().hasValue("");
        return byTestId(page, "invite-link").inputValue();
    }
}
