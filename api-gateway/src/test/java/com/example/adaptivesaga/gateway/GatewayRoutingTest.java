package com.example.adaptivesaga.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Routes go to the owning service and nothing else is exposed. Upstreams are JDK stub servers. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayRoutingTest {

    private static final List<String> ORCHESTRATOR_CALLS = new CopyOnWriteArrayList<>();
    private static final List<String> ORDER_CALLS = new CopyOnWriteArrayList<>();
    private static final HttpServer ORCHESTRATOR = stub("orchestrator", ORCHESTRATOR_CALLS);
    private static final HttpServer ORDER = stub("order", ORDER_CALLS);

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void upstreams(DynamicPropertyRegistry registry) {
        registry.add(
                "ORCHESTRATOR_URL",
                () -> "http://localhost:" + ORCHESTRATOR.getAddress().getPort());
        registry.add(
                "ORDER_SERVICE_URL",
                () -> "http://localhost:" + ORDER.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        ORCHESTRATOR.stop(0);
        ORDER.stop(0);
    }

    @BeforeEach
    void reset() {
        ORCHESTRATOR_CALLS.clear();
        ORDER_CALLS.clear();
    }

    @Test
    void startingAnOrderGoesToTheOrchestratorWithItsBody() throws Exception {
        HttpResponse<String> r = send("POST", "/api/orders", "{\"customerId\":\"c\"}");

        assertThat(r.statusCode()).isEqualTo(202);
        assertThat(r.body()).isEqualTo("orchestrator");
        assertThat(ORCHESTRATOR_CALLS).containsExactly("POST /api/orders {\"customerId\":\"c\"}");
        assertThat(ORDER_CALLS).isEmpty();
    }

    @Test
    void sagaStatusGoesToTheOrchestratorAndOrderStatusToTheOrderService() throws Exception {
        assertThat(send("GET", "/api/sagas/abc", null).body()).isEqualTo("orchestrator");
        assertThat(send("GET", "/api/orders/xyz", null).body()).isEqualTo("order");

        assertThat(ORCHESTRATOR_CALLS).containsExactly("GET /api/sagas/abc ");
        assertThat(ORDER_CALLS).containsExactly("GET /api/orders/xyz ");
    }

    @Test
    void unroutedPathsAndMethodsAreNotForwarded() throws Exception {
        assertThat(send("GET", "/internal/operations/k", null).statusCode()).isEqualTo(404);
        assertThat(send("GET", "/api/admin/recovery/pending", null).statusCode())
                .isEqualTo(404);
        assertThat(send("DELETE", "/api/orders/xyz", null).statusCode()).isIn(404, 405);
        assertThat(send("GET", "/actuator/env", null).statusCode()).isEqualTo(404);

        assertThat(ORCHESTRATOR_CALLS).isEmpty();
        assertThat(ORDER_CALLS).isEmpty();
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(
                        method,
                        body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpServer stub(String name, List<String> calls) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                calls.add(exchange.getRequestMethod() + " "
                        + exchange.getRequestURI().getPath() + " " + body);
                byte[] out = name.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders("POST".equals(exchange.getRequestMethod()) ? 202 : 200, out.length);
                exchange.getResponseBody().write(out);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
