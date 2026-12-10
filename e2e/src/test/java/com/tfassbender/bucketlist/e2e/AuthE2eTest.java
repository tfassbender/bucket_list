package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Page;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

class AuthE2eTest extends E2eBase {

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void registerLogOutAndLogInAgain(Viewport viewport) {
        Page page = newPage(viewport);
        String name = registerAndOpenHome(page);

        byTestId(page, "account-button").click();
        assertThat(byTestId(page, "account-display-name")).hasValue(name);
        byTestId(page, "logout-button").click();
        assertThat(byTestId(page, "login-email")).isVisible();

        logIn(page, name);
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void pagesBehindLoginRedirectToLogin(Viewport viewport) {
        Page page = newPage(viewport);
        page.navigate(BASE_URL + "/account");

        assertThat(byTestId(page, "login-email")).isVisible();
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void wrongPasswordShowsAnError(Viewport viewport) {
        Page page = newPage(viewport);
        String name = registerAndOpenHome(page);
        byTestId(page, "account-button").click();
        byTestId(page, "logout-button").click();

        byTestId(page, "login-email").fill(name + "@example.com");
        byTestId(page, "login-password").fill("wrong-password");
        byTestId(page, "login-submit").click();

        assertThat(byTestId(page, "error-message")).isVisible();
    }
}
