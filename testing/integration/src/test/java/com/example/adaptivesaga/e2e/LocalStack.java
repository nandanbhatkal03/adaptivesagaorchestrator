package com.example.adaptivesaga.e2e;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;

/**
 * The whole system for one test run: PostgreSQL and RabbitMQ initialised exactly like the local stack
 * ({@code init-databases.sh}, {@code definitions.json}), plus the five packaged jars started as separate
 * JVMs with environment variables only. Passwords are random per run. Service logs go to
 * {@code target/e2e-logs/}.
 */
final class LocalStack implements AutoCloseable {

    private static final Path ROOT =
            Path.of(System.getProperty("e2e.root", "../..")).normalize();
    private static final String VERSION = System.getProperty("e2e.version", "0.1.0-SNAPSHOT");
    private static final Duration STARTUP = Duration.ofSeconds(120);

    private final Map<String, String> passwords = new HashMap<>();
    private final PostgreSQLContainer postgres;
    private final RabbitMQContainer rabbit;
    private final List<Process> processes = new ArrayList<>();
    private final HttpClient http = HttpClient.newHttpClient();
    private int gatewayPort;

    LocalStack() {
        for (String db : List.of("ORCHESTRATOR", "ORDER", "INVENTORY", "PAYMENT")) {
            passwords.put(db, UUID.randomUUID().toString());
        }
        postgres = new PostgreSQLContainer(System.getProperty("test.postgres.image"))
                .withDatabaseName("postgres")
                .withUsername("postgres")
                .withPassword(UUID.randomUUID().toString())
                .withCopyFileToContainer(
                        MountableFile.forHostPath(ROOT.resolve("infrastructure/postgres/init-databases.sh")),
                        "/docker-entrypoint-initdb.d/10-init-databases.sh")
                .withCopyFileToContainer(
                        MountableFile.forHostPath(ROOT.resolve("infrastructure/postgres/init-databases.sql")),
                        "/opt/adaptivesaga/init-databases.sql");
        passwords.forEach((db, pw) -> postgres.withEnv(db + "_DB_PASSWORD", pw));
        rabbit = new RabbitMQContainer(System.getProperty("test.rabbitmq.image"));
    }

    void start() throws Exception {
        postgres.start();
        rabbit.start();
        rabbit.copyFileToContainer(
                MountableFile.forHostPath(ROOT.resolve("infrastructure/rabbitmq/definitions.json")),
                "/tmp/definitions.json");
        ExecResult imported = rabbit.execInContainer("rabbitmqctl", "import_definitions", "/tmp/definitions.json");
        if (imported.getExitCode() != 0) {
            throw new IllegalStateException("definitions import failed: " + imported.getStderr());
        }

        int orderPort = freePort();
        int inventoryPort = freePort();
        int paymentPort = freePort();
        int orchestratorPort = freePort();
        gatewayPort = freePort();

        launch("order-service", orderPort, db("order"), Map.of());
        launch("inventory-service", inventoryPort, db("inventory"), Map.of("SPRING_PROFILES_ACTIVE", "demo"));
        launch("payment-service", paymentPort, db("payment"), Map.of("SPRING_PROFILES_ACTIVE", "fault"));
        launch(
                "saga-orchestrator",
                orchestratorPort,
                db("orchestrator"),
                Map.of(
                        "SAGA_RECOVERY_BASE_DELAY", "100ms",
                        "SAGA_RECOVERY_MAX_DELAY", "400ms",
                        "SAGA_RECOVERY_MAX_JITTER", "50ms"));
        launch(
                "api-gateway",
                gatewayPort,
                Map.of(),
                Map.of(
                        "ORCHESTRATOR_URL", "http://localhost:" + orchestratorPort,
                        "ORDER_SERVICE_URL", "http://localhost:" + orderPort));

        for (int port : List.of(orderPort, inventoryPort, paymentPort, orchestratorPort, gatewayPort)) {
            awaitReady(port);
        }
    }

    String gateway() {
        return "http://localhost:" + gatewayPort;
    }

    /** Read-only JDBC URL for a service database, for invariant checks as the superuser. */
    String jdbcUrl(String database) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + database;
    }

    String superuser() {
        return postgres.getUsername();
    }

    String superuserPassword() {
        return postgres.getPassword();
    }

    private Map<String, String> db(String service) {
        return Map.of(
                "DB_URL", jdbcUrl(service + "_db"),
                "DB_USER", service + "_svc",
                "DB_PASSWORD", passwords.get(service.toUpperCase(java.util.Locale.ROOT)));
    }

    private void launch(String module, int port, Map<String, String> db, Map<String, String> extra) throws IOException {
        Path jar = ROOT.resolve(module + "/target/" + module + "-" + VERSION + ".jar");
        if (!Files.isRegularFile(jar)) {
            throw new IllegalStateException(jar + " is missing: run the full reactor build (mvnw verify) first");
        }
        Path logs = Path.of("target/e2e-logs");
        Files.createDirectories(logs);
        ProcessBuilder pb = new ProcessBuilder(
                        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                        "-Duser.timezone=UTC",
                        "-Xmx384m",
                        "-jar",
                        jar.toString())
                .redirectErrorStream(true)
                .redirectOutput(logs.resolve(module + ".log").toFile());
        Map<String, String> env = pb.environment();
        env.put("SERVER_PORT", Integer.toString(port));
        env.put("RABBITMQ_HOST", rabbit.getHost());
        env.put("RABBITMQ_PORT", Integer.toString(rabbit.getAmqpPort()));
        env.put("RABBITMQ_USER", rabbit.getAdminUsername());
        env.put("RABBITMQ_PASSWORD", rabbit.getAdminPassword());
        env.putAll(db);
        env.putAll(extra);
        processes.add(pb.start());
    }

    private void awaitReady(int port) throws Exception {
        long deadline = System.nanoTime() + STARTUP.toNanos();
        URI uri = URI.create("http://localhost:" + port + "/actuator/health/readiness");
        while (System.nanoTime() < deadline) {
            for (Process p : processes) {
                if (!p.isAlive()) {
                    throw new IllegalStateException("a service exited during startup; see target/e2e-logs/");
                }
            }
            try {
                HttpResponse<String> r =
                        http.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 200 && r.body().contains("\"UP\"")) {
                    return;
                }
            } catch (IOException notYet) {
                // not listening yet
            }
            Thread.sleep(500);
        }
        throw new IllegalStateException("service on port " + port + " not ready within " + STARTUP);
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Override
    public void close() {
        for (Process p : processes) {
            p.destroy();
        }
        for (Process p : processes) {
            try {
                if (!p.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                p.destroyForcibly();
            }
        }
        rabbit.stop();
        postgres.stop();
    }
}
