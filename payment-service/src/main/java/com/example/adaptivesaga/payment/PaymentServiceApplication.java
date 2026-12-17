package com.example.adaptivesaga.payment;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Payment participant service. Owns payment_db only; talks to the orchestrator only through common-contracts. */
@SpringBootApplication
public class PaymentServiceApplication {

    public static void main(String[] args) {
        // All services run in UTC. The JDBC driver sends the JVM zone to PostgreSQL on connect, and host
        // zones such as the legacy "Asia/Calcutta" alias are rejected by PostgreSQL 18; UTC also keeps
        // timestamps comparable across services and experiment runs.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(PaymentServiceApplication.class, args);
    }
}
