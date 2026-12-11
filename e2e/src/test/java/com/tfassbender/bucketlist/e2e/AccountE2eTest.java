package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ColorScheme;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Token revocation: a password change and "log out on all devices" end the sessions on other devices, while
 * the current device stays logged in. Each "device" is a separate browser context.
 */
class AccountE2eTest extends E2eBase {

    private static final String NEW_PASSWORD = "another-secret-password";

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void changingThePasswordLogsOutOtherDevices(Viewport viewport) {
        Page phone = newPage(viewport);
        String name = registerAndOpenHome(phone);
        Page laptop = newPage(viewport);
        logIn(laptop, name);
        waitForNextSecond(laptop);

        byTestId(phone, "account-button").click();
        byTestId(phone, "change-password-current").fill(PASSWORD);
        byTestId(phone, "change-password-new").fill(NEW_PASSWORD);
        byTestId(phone, "change-password-submit").click();
        assertThat(byTestId(phone, "change-password-current")).hasValue("");

        assertStillLoggedIn(phone);
        assertLoggedOut(laptop);

        // The old password no longer works, the new one does.
        byTestId(laptop, "login-email").fill(name + "@example.com");
        byTestId(laptop, "login-password").fill(PASSWORD);
        byTestId(laptop, "login-submit").click();
        assertThat(byTestId(laptop, "error-message")).isVisible();
        logIn(laptop, name, NEW_PASSWORD);
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void logOutOnAllDevicesKeepsOnlyThisDeviceLoggedIn(Viewport viewport) {
        Page phone = newPage(viewport);
        String name = registerAndOpenHome(phone);
        Page laptop = newPage(viewport);
        logIn(laptop, name);
        waitForNextSecond(laptop);

        byTestId(phone, "account-button").click();
        byTestId(phone, "logout-all-button").click();
        byTestId(phone, "confirm-dialog-confirm").click();
        assertThat(byTestId(phone, "logout-all-done")).isVisible();

        assertStillLoggedIn(phone);
        assertLoggedOut(laptop);
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void themeIsStoredInTheAccountAndSystemFollowsTheDevice(Viewport viewport) {
        Page phone = newPage(viewport);
        String name = registerAndOpenHome(phone);
        phone.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.DARK));
        assertThat(phone.locator("html")).hasAttribute("data-theme", "dark");
        // "system" (the default) follows the device setting.
        phone.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.LIGHT));
        assertThat(phone.locator("html")).hasAttribute("data-theme", "light");

        byTestId(phone, "account-button").click();
        byTestId(phone, "account-theme").selectOption("dark");
        assertThat(phone.locator("html")).hasAttribute("data-theme", "dark");

        // Another device with a light system setting gets the account's theme after logging in.
        Page laptop = newPage(viewport);
        laptop.emulateMedia(new Page.EmulateMediaOptions().setColorScheme(ColorScheme.LIGHT));
        logIn(laptop, name);
        assertThat(laptop.locator("html")).hasAttribute("data-theme", "dark");
        laptop.reload();
        assertThat(byTestId(laptop, "space-switcher")).isVisible();
        assertThat(laptop.locator("html")).hasAttribute("data-theme", "dark");
    }

    /**
     * Revocation has JWT `iat` precision (whole seconds): a token issued in the same second as the revocation
     * stays valid, so the fresh token of the current device works. Wait, so the other login is older.
     */
    private static void waitForNextSecond(Page page) {
        page.waitForTimeout(1100);
    }

    private static void assertStillLoggedIn(Page page) {
        page.navigate(BASE_URL + "/");
        assertThat(byTestId(page, "space-switcher")).isVisible();
    }

    /** The revoked token is rejected with 401 on the next request, which sends the user to the login page. */
    private static void assertLoggedOut(Page page) {
        page.navigate(BASE_URL + "/");
        assertThat(byTestId(page, "login-email")).isVisible();
    }
}
