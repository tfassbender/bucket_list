package com.tfassbender.bucketlist.e2e;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.microsoft.playwright.CDPSession;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Mouse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Drag-and-drop reordering of items and lists by the handle: with the mouse on desktop, with a long press + touch move on mobile. */
class ReorderE2eTest extends E2eBase {

    /** dnd-kit's touch sensor activates after a 200 ms long press. */
    private static final int LONG_PRESS_MILLIS = 300;
    private static final int MOVE_STEPS = 10;

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void itemsCanBeReorderedByDragAndDrop(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Reihenfolge");
        byTestId(page, "edit-toggle").click();
        quickAdd(page, "Island", "Japan", "Neuseeland");
        assertThat(byTestId(page, "item-title")).hasText(new String[] {"Island", "Japan", "Neuseeland"});

        Locator handle = itemRow(page, "Island").getByTestId("item-drag-handle");
        Locator target = itemRow(page, "Neuseeland");
        drag(page, viewport, handle, target);

        assertThat(byTestId(page, "item-title")).hasText(new String[] {"Japan", "Neuseeland", "Island"});
        // The new order is stored on the server.
        page.reload();
        assertThat(byTestId(page, "item-title")).hasText(new String[] {"Japan", "Neuseeland", "Island"});
    }

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void listsCanBeReorderedOnTheHomePage(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        for (String title : new String[] {"Reisen", "Essen", "Sport"}) {
            createList(page, title);
            byTestId(page, "back-button").click();
        }
        Locator titles = byTestId(page, "list-row-title");
        assertThat(titles).hasText(new String[] {"Reisen", "Essen", "Sport"});

        byTestId(page, "edit-toggle").click();
        Locator handle = listRow(page, "Reisen").getByTestId("list-drag-handle");
        drag(page, viewport, handle, listRow(page, "Sport"));
        assertThat(titles).hasText(new String[] {"Essen", "Sport", "Reisen"});
        byTestId(page, "edit-done").click();
        assertThat(byTestId(page, "list-drag-handle")).hasCount(0);

        page.reload();
        assertThat(titles).hasText(new String[] {"Essen", "Sport", "Reisen"});
    }

    /** The edit-mode row of a list: the handle sits next to the card, so the card's parent is the row. */
    private static Locator listRow(Page page, String title) {
        return byTestId(page, "list-drag-handle").locator("..")
                .filter(new Locator.FilterOptions().setHasText(title));
    }

    private static void drag(Page page, Viewport viewport, Locator handle, Locator target) {
        if (viewport.mobile) {
            touchDrag(page, handle, target);
        }
        else {
            mouseDrag(page, handle, target);
        }
    }

    private static void mouseDrag(Page page, Locator handle, Locator target) {
        BoundingBox from = handle.boundingBox();
        BoundingBox to = target.boundingBox();
        page.mouse().move(centerX(from), centerY(from));
        page.mouse().down();
        page.mouse().move(centerX(from), belowCenter(to), new Mouse.MoveOptions().setSteps(MOVE_STEPS));
        page.mouse().up();
    }

    /** Playwright has no touch-move API, so the touch events are sent through the Chrome DevTools Protocol. */
    private static void touchDrag(Page page, Locator handle, Locator target) {
        BoundingBox from = handle.boundingBox();
        BoundingBox to = target.boundingBox();
        CDPSession cdp = page.context().newCDPSession(page);
        double x = centerX(from);
        double startY = centerY(from);
        double endY = belowCenter(to);

        cdp.send("Input.dispatchTouchEvent", touchEvent("touchStart", x, startY));
        page.waitForTimeout(LONG_PRESS_MILLIS);
        for (int step = 1; step <= MOVE_STEPS; step++) {
            double y = startY + (endY - startY) * step / MOVE_STEPS;
            cdp.send("Input.dispatchTouchEvent", touchEvent("touchMove", x, y));
        }
        cdp.send("Input.dispatchTouchEvent", touchEvent("touchEnd", x, endY));
        cdp.detach();
    }

    private static JsonObject touchEvent(String type, double x, double y) {
        JsonArray points = new JsonArray();
        if (!type.equals("touchEnd")) {
            JsonObject point = new JsonObject();
            point.addProperty("x", x);
            point.addProperty("y", y);
            points.add(point);
        }
        JsonObject event = new JsonObject();
        event.addProperty("type", type);
        event.add("touchPoints", points);
        return event;
    }

    private static double centerX(BoundingBox box) {
        return box.x + box.width / 2;
    }

    private static double centerY(BoundingBox box) {
        return box.y + box.height / 2;
    }

    /** Slightly below the target's center, so the dragged item lands after it. */
    private static double belowCenter(BoundingBox box) {
        return box.y + box.height * 0.75;
    }
}
