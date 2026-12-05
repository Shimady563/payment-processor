package com.shimady.payment.processor.config;

import com.shimady.payment.processor.config.containers.PaymentKeycloakContainer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import static com.shimady.payment.processor.config.containers.PaymentKeycloakContainer.REALM_NAME;

@Slf4j
public class KeycloakContextInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        var container = PaymentKeycloakContainer.getInstance();
        log.info(String.valueOf(container.isRunning()));
        TestPropertyValues.of(
                "spring.security.oauth2.resourceserver.jwt.issuer-uri=" + container.getIssuerUrl(REALM_NAME),
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=" + container.getJwksUri(REALM_NAME)
        ).applyTo(applicationContext.getEnvironment());
    }
}
