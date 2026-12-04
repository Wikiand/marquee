package com.marquee.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.marquee.database.Database;
import com.marquee.repository.FilmRepository;
import com.marquee.repository.GenreRepository;
import com.marquee.repository.ScreeningRepository;
import com.marquee.service.FilmService;
import com.marquee.service.GenreService;
import com.marquee.service.ScreeningService;
import com.marquee.web.TemplateRenderer;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HomeHandlerTest {

    @TempDir
    Path tempDir;

    private Database database;
    private HttpServer server;
    private ExecutorService executor;
    private HttpClient client;
    private ObjectMapper mapper;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("home.db"));
        database.initialize();

        FilmService filmService =
            new FilmService(new FilmRepository(database));

        GenreService genreService =
            new GenreService(new GenreRepository(database));

        ScreeningService screeningService =
            new ScreeningService(new ScreeningRepository(database));

        TemplateRenderer renderer = new TemplateRenderer();

        server = HttpServer.create(
            new InetSocketAddress("127.0.0.1", 0), 0
        );

        server.createContext(
            "/films",
            new FilmHandler(
                filmService,
                screeningService,
                genreService,
                renderer
            )
        );

        server.createContext(
            "/",
            new HomeHandler(filmService, genreService, renderer)
        );

        executor = Executors.newFixedThreadPool(2);
        server.setExecutor(executor);
        server.start();

        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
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
    void homepageRendersFeaturedFilmAndHtmlHeaders() throws Exception {
        createFilm("Arrival", 2016);

        HttpResponse<String> response = request("GET", "/", null);

        assertEquals(200, response.statusCode());

        assertTrue(response.headers()
            .firstValue("Content-Type")
            .orElse("")
            .startsWith("text/html"));

        assertEquals(
            "no-store",
            response.headers().firstValue("Cache-Control").orElse("")
        );

        assertEquals(
            "nosniff",
            response.headers()
                .firstValue("X-Content-Type-Options")
                .orElse("")
        );

        assertTrue(response.body().contains("Arrival"));
        assertTrue(response.body().contains("FEATURED FILM"));
        assertTrue(response.body().contains("Discover movies"));
        assertTrue(response.body().contains("/films"));
    }

    @Test
    void homepageRendersEmptyCatalogueState() throws Exception {
        HttpResponse<String> response = request("GET", "/", null);

        assertEquals(200, response.statusCode());

        assertTrue(response.body().contains(
            "Your next favourite film starts here."
        ));

        assertTrue(response.body().contains(
            "The catalogue is waiting for its first films."
        ));

        assertFalse(response.body().contains("FEATURED FILM"));
        assertFalse(response.body().contains("Discover movies"));
    }

    @Test
    void unsupportedMethodReturns405AndAllowHeader() throws Exception {
        HttpResponse<String> response =
            request("POST", "/", "{}");

        assertEquals(405, response.statusCode());

        assertEquals(
            "GET",
            response.headers().firstValue("Allow").orElse("")
        );

        assertTrue(response.headers()
            .firstValue("Content-Type")
            .orElse("")
            .startsWith("application/json"));

        JsonNode error = mapper.readTree(response.body()).get("error");

        assertEquals(405, error.get("code").asInt());
        assertEquals(
            "Method not allowed",
            error.get("message").asText()
        );
    }

    @Test
    void unknownPathReturns404() throws Exception {
        HttpResponse<String> response =
            request("GET", "/unknown", null);

        assertEquals(404, response.statusCode());

        JsonNode error = mapper.readTree(response.body()).get("error");

        assertEquals(404, error.get("code").asInt());
        assertEquals("Route not found", error.get("message").asText());
    }

    private void createFilm(String title, int year) throws Exception {
        HttpResponse<String> response = request(
            "POST",
            "/films",
            "{\"title\":\"" + title + "\",\"year\":" + year + "}"
        );

        assertEquals(201, response.statusCode());
    }

    private HttpResponse<String> request(
            String method,
            String path,
            String body
    ) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + path));

        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json");
            builder.method(
                method,
                HttpRequest.BodyPublishers.ofString(body)
            );
        }

        return client.send(
            builder.build(),
            HttpResponse.BodyHandlers.ofString()
        );
    }
}
