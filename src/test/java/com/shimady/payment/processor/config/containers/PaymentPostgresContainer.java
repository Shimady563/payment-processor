package com.shimady.payment.processor.config.containers;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

public class PaymentPostgresContainer extends PostgreSQLContainer {
    private static final String IMAGE = "postgres:17-alpine";
    private static final PaymentPostgresContainer CONTAINER = new PaymentPostgresContainer();

    private PaymentPostgresContainer() {
        super(DockerImageName.parse(IMAGE));
        withUrlParam("currentSchema", "payment");
        withInitScript("init/postgres-init.sql");
        withStartupTimeout(Duration.ofMinutes(3));
    }

    public static PaymentPostgresContainer getInstance() {
        if (!CONTAINER.isRunning()) {
            CONTAINER.start();
        }
        return CONTAINER;
    }
}
