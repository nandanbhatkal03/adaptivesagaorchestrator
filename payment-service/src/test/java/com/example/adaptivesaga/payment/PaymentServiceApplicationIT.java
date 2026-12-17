package com.example.adaptivesaga.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** M3 smoke test: the service boots on a real PostgreSQL, migrates, reports healthy, and hides internals. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class PaymentServiceApplicationIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(System.getProperty("test.postgres.image"));

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void readinessAndLivenessAreUp() throws Exception {
        assertThat(get("/actuator/health/readiness").body()).contains("\"status\":\"UP\"");
        assertThat(get("/actuator/health/liveness").body()).contains("\"status\":\"UP\"");
    }

    @Test
    void flywayCreatedTheBaselineSchema() {
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success and version = '1'", Integer.class);
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);

        assertThat(applied).isEqualTo(1);
        assertThat(tables).contains("payment", "inbox_message", "idempotency_record", "outbox_message");
    }

    @Test
    void databaseRejectsANonPositivePaymentAmount() {
        assertThatThrownBy(() -> jdbc.update(
                        "insert into payment (payment_id, order_id, customer_id, amount, currency, status) values (?, ?, 'c-1', 0.00, 'EUR', 'AUTHORIZED')",
                        UUID.randomUUID(),
                        UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseAllowsOnlyOnePaymentPerOrder() {
        UUID orderId = UUID.randomUUID();
        String insert =
                "insert into payment (payment_id, order_id, customer_id, amount, currency, status) values (?, ?, 'c-1', 10.00, 'EUR', 'AUTHORIZED')";
        jdbc.update(insert, UUID.randomUUID(), orderId);

        assertThatThrownBy(() -> jdbc.update(insert, UUID.randomUUID(), orderId))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void databaseRejectsASecondRecordForTheSameIdempotencyKey() {
        String insert =
                "insert into idempotency_record (idempotency_key, saga_id, step_name, outcome, result_type, result_payload)"
                        + " values (?, ?, 'CREATE_ORDER', 'COMMITTED', 'ORDER_CREATED', '{}')";
        String key = UUID.randomUUID() + ":CREATE_ORDER:EXECUTE";
        jdbc.update(insert, key, UUID.randomUUID());

        assertThatThrownBy(() -> jdbc.update(insert, key, UUID.randomUUID())).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void unknownPathsReturnProblemDetailsWithoutInternals() throws Exception {
        HttpResponse<String> response = get("/no-such-path");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(ct -> assertThat(ct).startsWith("application/problem+json"));
        assertThat(response.body()).doesNotContain("trace", "exception", "org.springframework");
    }

    @Test
    void onlyHealthAndInfoActuatorEndpointsAreExposed() throws Exception {
        assertThat(get("/actuator/env").statusCode()).isEqualTo(404);
        assertThat(get("/actuator/beans").statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
