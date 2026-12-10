package com.tfassbender.bucketlist.e2e;

import com.microsoft.playwright.APIResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Smoke test: the dev server proxies /api to a running backend. */
class HealthE2eTest extends E2eBase {

    @Test
    void backendIsReachableThroughTheFrontendProxy() {
        APIResponse response = newPage(Viewport.DESKTOP).request().get(BASE_URL + "/api/health");

        assertEquals(200, response.status());
        assertTrue(response.text().contains("\"UP\""));
    }
}
