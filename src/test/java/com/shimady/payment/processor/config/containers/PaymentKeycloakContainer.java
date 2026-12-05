package com.shimady.payment.processor.config.containers;

import dasniko.testcontainers.keycloak.KeycloakContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

public class PaymentKeycloakContainer extends KeycloakContainer {
    public static final String REALM_NAME = "test";
    private static final String IMAGE = "quay.io/keycloak/keycloak:26.8";
    private static final PaymentKeycloakContainer CONTAINER = new PaymentKeycloakContainer();

    private PaymentKeycloakContainer() {
        super(DockerImageName.parse(IMAGE));
        withRealmImportFile("init/test-realm.json");
        withStartupTimeout(Duration.ofMinutes(3));
    }

    public static PaymentKeycloakContainer getInstance() {
        if (!CONTAINER.isRunning()) {
            CONTAINER.start();
        }
        return CONTAINER;
    }
}
