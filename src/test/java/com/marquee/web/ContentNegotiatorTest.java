package com.marquee.web;

import com.sun.net.httpserver.Headers;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentNegotiatorTest {

    @Test
    void missingAcceptHeaderDefaultsToJson() {
        assertFalse(ContentNegotiator.prefersHtml(new Headers()));
    }

    @Test
    void blankAcceptHeaderDefaultsToJson() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("   ")
        ));
    }

    @Test
    void prefersHtmlWhenHtmlIsRequested() {
        assertTrue(ContentNegotiator.prefersHtml(
            headers("text/html")
        ));
    }

    @Test
    void prefersJsonWhenJsonIsRequested() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("application/json")
        ));
    }

    @Test
    void equalPreferencesDefaultToJson() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("*/*")
        ));
    }

    @Test
    void prefersHtmlWhenItsQualityIsHigher() {
        assertTrue(ContentNegotiator.prefersHtml(
            headers("text/html;q=0.9, application/json;q=0.5")
        ));
    }

    @Test
    void prefersJsonWhenItsQualityIsHigher() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("text/html;q=0.4, application/json;q=0.9")
        ));
    }

    @Test
    void malformedHtmlQualityIsTreatedAsZero() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("text/html;q=invalid, application/json")
        ));
    }

    @Test
    void outOfRangeHtmlQualityIsTreatedAsZero() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("text/html;q=1.5, application/json;q=0.2")
        ));
    }

    @Test
    void supportsTextCategoryWildcard() {
        assertTrue(ContentNegotiator.prefersHtml(
            headers("text/*;q=0.9, application/json;q=0.4")
        ));
    }

    @Test
    void supportsApplicationCategoryWildcard() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("text/html;q=0.4, application/*;q=0.9")
        ));
    }

    @Test
    void explicitHtmlPreferenceOverridesGeneralWildcard() {
        assertFalse(ContentNegotiator.prefersHtml(
            headers("text/html;q=0, */*;q=1")
        ));
    }

    private Headers headers(String accept) {
        Headers headers = new Headers();
        headers.set("Accept", accept);
        return headers;
    }
}
