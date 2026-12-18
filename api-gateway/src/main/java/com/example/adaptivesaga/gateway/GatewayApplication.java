package com.example.adaptivesaga.gateway;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Public API entry point (blueprint §8.2). It only routes; it owns no data and holds no business logic.
 * Routes are declared in {@code application.yml}; anything not routed returns 404.
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(GatewayApplication.class, args);
    }
}
