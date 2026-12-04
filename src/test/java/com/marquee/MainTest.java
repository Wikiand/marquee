package com.marquee;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.marquee.database.Database;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {

    @TempDir
    Path tempDir;

    private HttpServer server;
    private ExecutorService executor;
    private HttpClient client;
    private ObjectMapper mapper;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        Database database =
            new Database(tempDir.resolve("main-test.db"));
        database.initialize();

        executor = Executors.newFixedThreadPool(4);

        server = Main.createServer(
            database,
            new InetSocketAddress("127.0.0.1", 0),
            executor
        );

        server.start();

        baseUrl = "http://127.0.0.1:"
            + server.getAddress().getPort();

        client = HttpClient.newHttpClient();
        mapper = new ObjectMapper();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }

        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Test
    void healthEndpointReturnsSuccessfulJsonResponse()
            throws Exception {

        HttpResponse<String> response = request("GET", "/health");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers()
            .firstValue("Content-Type")
            .orElse("")
            .startsWith("application/json"));
        assertEquals(
            "no-store",
            response.headers()
                .firstValue("Cache-Control")
                .orElse("")
        );

        JsonNode body = mapper.readTree(response.body());

        assertEquals("ok", body.get("status").asText());
        assertEquals("Marquee", body.get("service").asText());
    }

    @Test
    void healthEndpointRejectsUnsupportedMethods()
            throws Exception {

        HttpResponse<String> response = request("POST", "/health");

        assertEquals(405, response.statusCode());

        JsonNode error = mapper.readTree(response.body())
            .get("error");

        assertEquals(405, error.get("code").asInt());
        assertEquals(
            "Method not allowed",
            error.get("message").asText()
        );
    }

    @Test
    void applicationRoutesAreRegisteredAndRespond()
            throws Exception {

        String[] paths = {
            "/",
            "/films",
            "/genres",
            "/screenings"
        };

        for (String path : paths) {
            HttpResponse<String> response = request("GET", path);

            assertEquals(
                200,
                response.statusCode(),
                "Unexpected response for route " + path
            );
        }
    }

    private HttpResponse<String> request(
            String method,
            String path
    ) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + path))
            .method(method, HttpRequest.BodyPublishers.noBody())
            .build();

        return client.send(
            request,
            HttpResponse.BodyHandlers.ofString()
        );
    }
}
