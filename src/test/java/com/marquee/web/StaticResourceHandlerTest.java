package com.marquee.web;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaticResourceHandlerTest {

    private HttpServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(
            new InetSocketAddress("127.0.0.1", 0), 0
        );
        server.createContext("/static", new StaticResourceHandler());
        server.start();

        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void getCssReturnsResourceWithCorrectHeaders() throws Exception {
        HttpResponse<String> response = get("/static/css/style.css");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type")
            .orElse("").startsWith("text/css"));
        assertEquals(
            "no-store",
            response.headers().firstValue("Cache-Control").orElse("")
        );
        assertFalse(response.body().isBlank());
    }

    @Test
    void getImageReturnsJpegWithCorrectContentType() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/static/images/film-1.jpg"))
            .GET()
            .build();

        HttpResponse<byte[]> response = client.send(
            request, HttpResponse.BodyHandlers.ofByteArray()
        );

        assertEquals(200, response.statusCode());
        assertEquals(
            "image/jpeg",
            response.headers().firstValue("Content-Type").orElse("")
        );
        assertTrue(response.body().length > 0);
    }

    @Test
    void missingResourceReturns404() throws Exception {
        HttpResponse<String> response =
            get("/static/css/missing.css");

        assertEquals(404, response.statusCode());
    }

    @Test
    void nonGetRequestReturns405AndAllowHeader() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/static/css/style.css"))
            .POST(HttpRequest.BodyPublishers.noBody())
            .build();

        HttpResponse<String> response = client.send(
            request, HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(405, response.statusCode());
        assertEquals(
            "GET",
            response.headers().firstValue("Allow").orElse("")
        );
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + path))
            .GET()
            .build();

        return client.send(
            request, HttpResponse.BodyHandlers.ofString()
        );
    }
}
