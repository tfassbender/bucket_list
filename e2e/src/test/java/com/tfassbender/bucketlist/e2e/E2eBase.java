package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Shared setup of the browser tests: one Chromium per test class and a fresh browser context per user.
 * Requires both dev servers ({@code ./gradlew :e2e:startE2eServers}); the tests fail if they are down.
 * The tests interact through {@code data-testid}s, so they don't depend on the UI language.
 */
abstract class E2eBase {

    static final String BASE_URL = System.getProperty("bucketlist.e2e.base-url", "http://localhost:5175");
    static final boolean HEADLESS = Boolean.parseBoolean(System.getProperty("playwright.headless", "true"));
    static final String PASSWORD = "secret-password";

    /** The two layouts every UI feature has to work in. */
    enum Viewport {
        DESKTOP(1280, 800, false),
        MOBILE(390, 844, true);

        final int width;
        final int height;
        final boolean mobile;

        Viewport(int width, int height, boolean mobile) {
            this.width = width;
            this.height = height;
            this.mobile = mobile;
        }
    }

    static Playwright playwright;
    static Browser browser;

    private final List<BrowserContext> contexts = new ArrayList<>();

    @BeforeAll
    static void launchBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(HEADLESS));
    }

    @AfterAll
    static void closeBrowser() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @AfterEach
    void closeContexts() {
        contexts.forEach(BrowserContext::close);
        contexts.clear();
    }

    /** A new browser context, i.e. a separate user session. */
    Page newPage(Viewport viewport) {
        BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(viewport.width, viewport.height)
                .setIsMobile(viewport.mobile)
                .setHasTouch(viewport.mobile)
                .setLocale("de-DE"));
        contexts.add(context);
        return context.newPage();
    }

    /** A display name that is unique per test run and valid (3–15 chars). */
    static String uniqueName() {
        return "e2e" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    static Locator byTestId(Page page, String testId) {
        return page.getByTestId(testId);
    }

    /** Registers a new account on the current page (the dev backend logs in directly) and returns its name. */
    static String register(Page page) {
        String name = uniqueName();
        byTestId(page, "register-email").fill(name + "@example.com");
        byTestId(page, "register-display-name").fill(name);
        byTestId(page, "register-password").fill(PASSWORD);
        byTestId(page, "register-submit").click();
        return name;
    }

    /** Registers and waits for the home page. */
    static String registerAndOpenHome(Page page) {
        page.navigate(BASE_URL + "/register");
        String name = register(page);
        assertThat(byTestId(page, "space-switcher")).isVisible();
        return name;
    }

    static void logIn(Page page, String name) {
        logIn(page, name, PASSWORD);
    }

    static void logIn(Page page, String name, String password) {
        page.navigate(BASE_URL + "/login");
        byTestId(page, "login-email").fill(name + "@example.com");
        byTestId(page, "login-password").fill(password);
        byTestId(page, "login-submit").click();
        assertThat(byTestId(page, "space-switcher")).isVisible();
    }

    /** Creates a list in the current space from the home page and waits for the list page. */
    static void createList(Page page, String title) {
        byTestId(page, "new-list-button").click();
        byTestId(page, "list-form-title").fill(title);
        byTestId(page, "icon-choice-plane").click();
        byTestId(page, "color-choice-mint").click();
        byTestId(page, "list-form-submit").click();
        assertThat(byTestId(page, "list-title")).hasText(title);
    }

    /**
     * Adds items with the quick-add field (the list page must be in edit mode). Each new item opens in edit
     * mode; going back returns to the list, still in edit mode.
     */
    static void quickAdd(Page page, String... titles) {
        for (String title : titles) {
            byTestId(page, "quick-add-input").fill(title);
            byTestId(page, "quick-add-input").press("Enter");
            assertThat(byTestId(page, "item-form-title")).hasValue(title);
            byTestId(page, "back-button").click();
            assertThat(itemRow(page, title)).isVisible();
        }
    }

    static Locator itemRow(Page page, String title) {
        return byTestId(page, "item-row").filter(new Locator.FilterOptions().setHasText(title));
    }

    /** Creates a shared space through the space switcher. */
    static void createSpace(Page page, String name) {
        byTestId(page, "space-switcher").click();
        byTestId(page, "create-space-button").click();
        byTestId(page, "create-space-name").fill(name);
        byTestId(page, "create-space-submit").click();
        assertThat(byTestId(page, "current-space-name")).hasText(name);
    }

    /** Opens the settings of the current space (from the home page). */
    static void openSpaceSettings(Page page) {
        page.navigate(BASE_URL + "/");
        byTestId(page, "space-switcher").click();
        byTestId(page, "space-settings-button").click();
    }

    /** Opens the space settings of the current space and creates an invite link. */
    static String createInviteLink(Page page) {
        openSpaceSettings(page);
        byTestId(page, "create-invite-button").click();
        assertThat(byTestId(page, "invite-link")).not().hasValue("");
        return byTestId(page, "invite-link").inputValue();
    }

    /** Registers a second user in a new browser context and lets them join through the invite link. */
    Page registerAndJoin(Viewport viewport, String inviteLink, String spaceName) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        page.navigate(inviteLink);
        byTestId(page, "invite-accept").click();
        assertThat(byTestId(page, "current-space-name")).hasText(spaceName);
        return page;
    }

    /** The space options in the (open) space switcher with the given name. */
    static Locator spaceOption(Page page, String name) {
        return byTestId(page, "space-option").filter(new Locator.FilterOptions().setHasText(name));
    }
}
