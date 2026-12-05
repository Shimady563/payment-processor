package com.shimady.payment.processor.config;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

import java.lang.annotation.*;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ContextConfiguration(initializers = {
        PostgresContextInitializer.class,
        KafkaContextInitializer.class,
        KeycloakContextInitializer.class
})
public @interface SpringBootIntegrationTest {
}
