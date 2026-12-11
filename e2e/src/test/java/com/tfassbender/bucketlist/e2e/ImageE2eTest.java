package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.FilePayload;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Photos of an item: resized in the browser, shown as thumbnails and in the lightbox, deleted in edit mode. */
class ImageE2eTest extends E2eBase {

    @ParameterizedTest
    @EnumSource(Viewport.class)
    void photosAreUploadedShownAndDeleted(Viewport viewport) {
        Page page = newPage(viewport);
        registerAndOpenHome(page);
        createList(page, "Fotos");
        byTestId(page, "edit-toggle").click();
        byTestId(page, "quick-add-input").fill("Island");
        byTestId(page, "quick-add-input").press("Enter");
        assertThat(byTestId(page, "item-form-title")).hasValue("Island");

        // A large landscape photo (must be scaled down to 2000 px) and a small portrait one.
        byTestId(page, "gallery-add-input").setInputFiles(new FilePayload[] {
                jpeg("landscape.jpg", 3000, 2000, Color.ORANGE),
                jpeg("portrait.jpg", 600, 900, Color.CYAN),
        });
        assertThat(byTestId(page, "gallery-image")).hasCount(2);
        assertThat(byTestId(page, "gallery-pending")).hasCount(0);
        assertTrue(naturalWidth(byTestId(page, "gallery-image").first().locator("img")) <= 480);

        byTestId(page, "edit-done").click();
        byTestId(page, "gallery-image").first().locator("button").click();
        assertThat(byTestId(page, "lightbox-counter")).containsText("1 / 2");
        assertEquals(2000, naturalWidth(byTestId(page, "lightbox-image")));
        byTestId(page, "lightbox-next").click();
        assertThat(byTestId(page, "lightbox-counter")).containsText("2 / 2");
        assertEquals(600, naturalWidth(byTestId(page, "lightbox-image")));

        // The back button closes the lightbox and stays on the item page.
        page.goBack();
        assertThat(byTestId(page, "lightbox")).isHidden();
        assertThat(byTestId(page, "item-title")).hasText("Island");

        byTestId(page, "back-button").click();
        assertThat(itemRow(page, "Island").getByTestId("item-photo-count")).hasText("2");

        itemRow(page, "Island").getByTestId("item-link-row").click();
        byTestId(page, "edit-toggle").click();
        byTestId(page, "gallery-image-remove").first().click();
        byTestId(page, "confirm-dialog-confirm").click();
        assertThat(byTestId(page, "gallery-image")).hasCount(1);
        page.reload();
        assertThat(byTestId(page, "gallery-image")).hasCount(1);
    }

    /** Waits until the image has loaded and returns its pixel width (after the browser's resizing). */
    private static int naturalWidth(Locator image) {
        image.evaluate("img => img.decode()");
        return ((Number) image.evaluate("img => img.naturalWidth")).intValue();
    }

    private static FilePayload jpeg(String name, int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setPaint(new GradientPaint(0, 0, color, width, height, Color.DARK_GRAY));
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "jpg", out);
            return new FilePayload(name, "image/jpeg", out.toByteArray());
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
