package com.example.adaptivesaga.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The M4 gate, end to end through the gateway against the real jars (B0, {@code saga.recovery.mode=FIXED}):
 * T01 success, T02 transient payment failure (fault profile), T04 inventory rejection and T04 payment decline.
 * Business effects are checked directly in the service databases, read-only.
 */
class OrderSagaEndToEndIT {

    private static final Set<String> TERMINAL =
            Set.of("COMPLETED", "FAILED_COMPENSATED", "FAILED_UNRECOVERABLE", "MANUAL_INTERVENTION_REQUIRED");

    private static LocalStack stack;
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeAll
    static void startStack() throws Exception {
        stack = new LocalStack();
        stack.start();
    }

    @AfterAll
    static void stopStack() {
        if (stack != null) {
            stack.close();
        }
    }

    @Test
    void t01OrderCompletesAndIsApproved() throws Exception {
        int[] before = stock("SKU-APPLE");
        JsonNode saga = runSaga("c-t01", "SKU-APPLE", 2, "59.90");

        assertThat(status(saga)).isEqualTo("COMPLETED");
        assertThat(sagaStates(saga)).containsExactly("STARTED", "RUNNING", "COMPLETED");
        assertThat(order(saga).get("status").stringValue()).isEqualTo("APPROVED");
        assertThat(stock("SKU-APPLE")).containsExactly(before[0] - 2, before[1] + 2);
        assertThat(paymentStatus(saga)).isEqualTo("AUTHORIZED");
    }

    @Test
    void t02TransientPaymentFailureIsRetriedAndTheOrderCompletes() throws Exception {
        JsonNode saga = runSaga("fault-transient-t02", "SKU-APPLE", 1, "12.50");

        assertThat(status(saga)).isEqualTo("COMPLETED");
        assertThat(sagaStates(saga))
                .containsExactly(
                        "STARTED",
                        "RUNNING",
                        "WAITING_FOR_RETRY",
                        "RUNNING",
                        "WAITING_FOR_RETRY",
                        "RUNNING",
                        "COMPLETED");
        assertThat(step(saga, "AUTHORIZE_PAYMENT").get("attemptCount").asInt()).isEqualTo(3);
        assertThat(paymentCount(saga)).isEqualTo(1);
    }

    @Test
    void t04InsufficientStockCancelsTheOrder() throws Exception {
        int[] before = stock("SKU-RARE");
        JsonNode saga = runSaga("c-t04-stock", "SKU-RARE", 5, "30.00");

        assertThat(status(saga)).isEqualTo("FAILED_COMPENSATED");
        assertThat(step(saga, "RESERVE_INVENTORY").get("status").stringValue()).isEqualTo("FAILED");
        assertThat(step(saga, "RESERVE_INVENTORY").get("attemptCount").asInt()).isEqualTo(3);
        assertThat(step(saga, "CREATE_ORDER").get("status").stringValue()).isEqualTo("COMPENSATED");
        assertThat(step(saga, "AUTHORIZE_PAYMENT").get("status").stringValue()).isEqualTo("PENDING");
        assertThat(order(saga).get("status").stringValue()).isEqualTo("CANCELLED");
        assertThat(stock("SKU-RARE")).containsExactly(before);
        assertThat(paymentCount(saga)).isZero();
    }

    @Test
    void t04PaymentDeclineReleasesStockAndCancelsTheOrder() throws Exception {
        int[] before = stock("SKU-PEAR");
        JsonNode saga = runSaga("c-t04-pay", "SKU-PEAR", 3, "20000.00");

        assertThat(status(saga)).isEqualTo("FAILED_COMPENSATED");
        assertThat(saga.get("compensations")
                        .valueStream()
                        .map(c -> c.get("stepName").stringValue() + "="
                                + c.get("status").stringValue()))
                .containsExactly("RESERVE_INVENTORY=COMPENSATED", "CREATE_ORDER=COMPENSATED");
        assertThat(order(saga).get("status").stringValue()).isEqualTo("CANCELLED");
        // Invariant 2: a cancelled order keeps no active reservation; the stock is back where it was.
        assertThat(stock("SKU-PEAR")).containsExactly(before);
        assertThat(reservationStatus(saga)).isEqualTo("RELEASED");
        assertThat(paymentStatus(saga)).isEqualTo("DECLINED");
    }

    private JsonNode runSaga(String customerId, String sku, int quantity, String amount) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "customerId", customerId,
                "lines", List.of(Map.of("sku", sku, "quantity", quantity)),
                "total", Map.of("amount", amount, "currency", "EUR")));
        HttpResponse<String> started = http.send(
                HttpRequest.newBuilder(URI.create(stack.gateway() + "/api/orders"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(started.statusCode()).as(started.body()).isEqualTo(202);
        String sagaUrl = json.readTree(started.body()).get("sagaUrl").stringValue();
        return await().atMost(Duration.ofSeconds(60))
                .pollInterval(Duration.ofMillis(250))
                .until(() -> json.readTree(get(sagaUrl).body()), n -> n.has("status") && TERMINAL.contains(status(n)));
    }

    private JsonNode order(JsonNode saga) throws Exception {
        HttpResponse<String> r = get("/api/orders/" + saga.get("orderId").stringValue());
        assertThat(r.statusCode()).isEqualTo(200);
        return json.readTree(r.body());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create(stack.gateway() + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static String status(JsonNode saga) {
        return saga.get("status").stringValue();
    }

    private static JsonNode step(JsonNode saga, String name) {
        return saga.get("steps")
                .valueStream()
                .filter(s -> name.equals(s.get("stepName").stringValue()))
                .findFirst()
                .orElseThrow();
    }

    private static List<String> sagaStates(JsonNode saga) {
        return saga.get("transitions")
                .valueStream()
                .filter(t -> "SAGA".equals(t.get("scope").stringValue()))
                .map(t -> t.get("to").stringValue())
                .toList();
    }

    private int[] stock(String sku) throws Exception {
        try (Connection c = connect("inventory_db");
                PreparedStatement ps =
                        c.prepareStatement("select available, reserved from product_stock where sku = ?")) {
            ps.setString(1, sku);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).as("demo stock for " + sku).isTrue();
                return new int[] {rs.getInt(1), rs.getInt(2)};
            }
        }
    }

    private String reservationStatus(JsonNode saga) throws Exception {
        return single("inventory_db", "select status from stock_reservation where order_id = ?::uuid", saga);
    }

    private String paymentStatus(JsonNode saga) throws Exception {
        return single("payment_db", "select status from payment where order_id = ?::uuid", saga);
    }

    private int paymentCount(JsonNode saga) throws Exception {
        return Integer.parseInt(
                single("payment_db", "select count(*)::text from payment where order_id = ?::uuid", saga));
    }

    private String single(String db, String sql, JsonNode saga) throws Exception {
        try (Connection c = connect(db);
                PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, saga.get("orderId").stringValue());
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getString(1);
            }
        }
    }

    private static Connection connect(String db) throws Exception {
        Connection c = DriverManager.getConnection(stack.jdbcUrl(db), stack.superuser(), stack.superuserPassword());
        c.setReadOnly(true);
        return c;
    }
}
