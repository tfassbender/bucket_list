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
    void aBannerShowsWhatTheOtherUserChangedMeanwhile(Viewport viewport) {
        Page tobias = newPage(viewport);
        registerAndOpenHome(tobias);
        createSpace(tobias, "Wir");
        createList(tobias, "Ideen");
        String listUrl = tobias.url();
        byTestId(tobias, "edit-toggle").click();
        quickAdd(tobias, "Kochkurs", "Segeln");
        byTestId(tobias, "edit-done").click();
        Page eva = registerAndJoin(viewport, createInviteLink(tobias), "Wir");

        // Tobias has the list cached, then leaves it while Eva changes it.
        tobias.navigate(listUrl);
        assertThat(itemRow(tobias, "Kochkurs")).isVisible();
        byTestId(tobias, "back-button").click();
        eva.navigate(listUrl);
        itemRow(eva, "Kochkurs").getByTestId("item-checkbox").click();
        assertThat(itemRow(eva, "Kochkurs")).isHidden(); // moved into the collapsed "done" section
        byTestId(eva, "edit-toggle").click();
        quickAdd(eva, "Tanzen");

        // Coming back (in-app, so the old list is cached) shows the banner and highlights the changes.
        byTestId(tobias, "list-row").first().click();
        assertThat(byTestId(tobias, "changed-banner")).isVisible();
        assertThat(itemRow(tobias, "Tanzen")).hasAttribute("data-changed", "true");
        assertThat(itemRow(tobias, "Segeln")).not().hasAttribute("data-changed", "true");
        byTestId(tobias, "done-section-toggle").click();
        assertThat(itemRow(tobias, "Kochkurs")).hasAttribute("data-changed", "true");
        byTestId(tobias, "changed-banner-dismiss").click();
        assertThat(byTestId(tobias, "changed-banner")).isHidden();
        assertThat(itemRow(tobias, "Tanzen")).not().hasAttribute("data-changed", "true");

        // Tobias' own changes don't trigger it.
        byTestId(tobias, "edit-toggle").click();
        quickAdd(tobias, "Klettern");
        byTestId(tobias, "edit-done").click();
        byTestId(tobias, "back-button").click();
        // Wait for the list refetch, so the check below isn't done before the banner could appear.
        tobias.waitForResponse(response -> response.url().endsWith(listApiPath(listUrl)),
                () -> byTestId(tobias, "list-row").first().click());
        assertThat(itemRow(tobias, "Klettern")).isVisible();
        assertThat(byTestId(tobias, "changed-banner")).isHidden();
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

        Page eva = registerAndJoin(viewport, inviteLink, "Zusammen");

        eva.navigate(listUrl);
        byTestId(eva, "edit-toggle").click();
        quickAdd(eva, "Kochkurs");

        tobias.navigate(listUrl);
        assertThat(itemRow(tobias, "Kochkurs")).isVisible();
    }

    /** The API path of a list page URL, e.g. /spaces/s/lists/l → /api/spaces/s/lists/l. */
    private static String listApiPath(String listUrl) {
        return "/api" + listUrl.substring(listUrl.indexOf("/spaces/"));
    }
}
