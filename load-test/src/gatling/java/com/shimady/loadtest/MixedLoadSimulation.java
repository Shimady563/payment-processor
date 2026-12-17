package com.shimady.loadtest;

import io.gatling.javaapi.core.PopulationBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.gatling.javaapi.core.CoreDsl.constantUsersPerSec;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

public class MixedLoadSimulation extends Simulation {
    private static final String DEFAULT_BASE_URL = "http://localhost:8080/api/v1";
    private static final String DEFAULT_KEYCLOAK_TOKEN_URL =
            "http://localhost:8081/realms/payment/protocol/openid-connect/token";
    private static final String DEFAULT_KAFKA_TOPIC = "tasks-in";
    private static final String DEFAULT_KAFKA_BOOTSTRAP_SERVERS = "localhost:9092";
    private static final String DEFAULT_USERNAME = "user";
    private static final String DEFAULT_PASSWORD = "user-password";
    private static final int DEFAULT_DURATION_SECONDS = 60;
    private static final int MIN_TASK_WORKLOAD_MILLIS = 300;
    private static final int MAX_TASK_WORKLOAD_MILLIS = 500;
    private static final double DEFAULT_KAFKA_RATE = 1;
    private static final double DEFAULT_REST_RATE = 1;
    private static final Pattern ACCESS_TOKEN_PATTERN = Pattern.compile("\\\"access_token\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final int MIN_TASK_ID = 50;
    private static final int MAX_TASK_ID = 80000;

    public MixedLoadSimulation() {
        LoadTestConfiguration configuration = LoadTestConfiguration.fromEnvironment();
        System.out.printf("Starting mixed load: Kafka %.2f/s, REST %.2f/s, duration %ds%n",
                configuration.kafkaRate(), configuration.restRate(), configuration.durationSeconds());

        KafkaProducer<String, String> kafkaProducer = createKafkaProducer(configuration);
        registerKafkaProducerShutdownHook(kafkaProducer);

        HttpProtocolBuilder httpProtocol = http
                .baseUrl(configuration.baseUrl())
                .acceptHeader("application/json");

        List<PopulationBuilder> populations = new ArrayList<>();
        addKafkaPopulation(populations, configuration, kafkaProducer);
        addRestPopulation(populations, configuration, httpProtocol);

        if (populations.isEmpty()) {
            throw new IllegalArgumentException("Set KAFKA_RATE or REST_RATE to a value greater than zero");
        }

        setUp(populations.toArray(PopulationBuilder[]::new))
                .maxDuration(Duration.ofSeconds(configuration.durationSeconds() + 15L));
    }

    private static void addKafkaPopulation(
            List<PopulationBuilder> populations,
            LoadTestConfiguration configuration,
            KafkaProducer<String, String> producer
    ) {
        if (configuration.kafkaRate() <= 0) {
            return;
        }

        ScenarioBuilder kafkaScenario = scenario("Kafka task production")
                .exec(session -> {
                    UUID messageId = UUID.randomUUID();
                    producer.send(new ProducerRecord<>(
                            configuration.kafkaTopic(),
                            messageId.toString(),
                            createTaskMessage(messageId, randomTaskWorkload())
                    ));
                    return session;
                });

        populations.add(kafkaScenario.injectOpen(constantUsersPerSec(configuration.kafkaRate())
                .during(Duration.ofSeconds(configuration.durationSeconds()))));
    }

    private static void addRestPopulation(
            List<PopulationBuilder> populations,
            LoadTestConfiguration configuration,
            HttpProtocolBuilder httpProtocol
    ) {
        if (configuration.restRate() <= 0) {
            return;
        }

        ScenarioBuilder restScenario = scenario("Authenticated REST reads")
                .exec(http("Get task by id")
                        .get("/tasks")
                        .queryParam("id", session -> randomTaskId())
                        .header("Authorization", "Bearer " + configuration.accessToken())
                        .check(status().in(200, 404)));

        populations.add(restScenario.injectOpen(constantUsersPerSec(configuration.restRate())
                        .during(Duration.ofSeconds(configuration.durationSeconds())))
                .protocols(httpProtocol));
    }

    private static KafkaProducer<String, String> createKafkaProducer(LoadTestConfiguration configuration) {
        Properties properties = new Properties();
        properties.put("bootstrap.servers", configuration.kafkaBootstrapServers());
        properties.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        properties.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        properties.put("acks", "1");
        return new KafkaProducer<>(properties);
    }

    private static void registerKafkaProducerShutdownHook(KafkaProducer<String, String> producer) {
        Runtime.getRuntime().addShutdownHook(
                new Thread(producer::close, "load-test-kafka-producer-shutdown")
        );
    }

    private static String createTaskMessage(UUID messageId, Duration workload) {
        return "{\"messageId\":\"" + messageId
                + "\",\"name\":\"load-test-" + messageId
                + "\",\"workloadTime\":\"" + workload + "\"}";
    }

    private static Duration randomTaskWorkload() {
        int workloadMillis = ThreadLocalRandom.current()
                .nextInt(MIN_TASK_WORKLOAD_MILLIS, MAX_TASK_WORKLOAD_MILLIS + 1);
        return Duration.ofMillis(workloadMillis);
    }

    private static int randomTaskId() {
        return ThreadLocalRandom.current()
                .nextInt(MIN_TASK_ID, MAX_TASK_ID + 1);
    }

    private static String requestAccessToken(String tokenUrl, String username, String password) {
        String form = "grant_type=password"
                + "&client_id=payment-processor"
                + "&username=" + encodeFormValue(username)
                + "&password=" + encodeFormValue(password);
        HttpRequest request = HttpRequest.newBuilder(URI.create(tokenUrl))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Keycloak returned HTTP " + response.statusCode());
            }
            return extractAccessToken(response.body());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not obtain test token from Keycloak", exception);
        }
    }

    private static String extractAccessToken(String responseBody) {
        Matcher matcher = ACCESS_TOKEN_PATTERN.matcher(responseBody);
        if (!matcher.find()) {
            throw new IllegalStateException("Keycloak response did not contain an access token");
        }
        return matcher.group(1);
    }

    private static String encodeFormValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private record LoadTestConfiguration(
            String baseUrl,
            String keycloakTokenUrl,
            String kafkaTopic,
            String kafkaBootstrapServers,
            String username,
            String password,
            int durationSeconds,
            double kafkaRate,
            double restRate
    ) {
        private static LoadTestConfiguration fromEnvironment() {
            return new LoadTestConfiguration(
                    environment("BASE_URL", DEFAULT_BASE_URL),
                    environment("KEYCLOAK_TOKEN_URL", DEFAULT_KEYCLOAK_TOKEN_URL),
                    environment("KAFKA_TOPIC", DEFAULT_KAFKA_TOPIC),
                    environment("KAFKA_BOOTSTRAP_SERVERS", DEFAULT_KAFKA_BOOTSTRAP_SERVERS),
                    environment("TEST_USERNAME", DEFAULT_USERNAME),
                    environment("TEST_PASSWORD", DEFAULT_PASSWORD),
                    integerEnvironment("DURATION_SECONDS", DEFAULT_DURATION_SECONDS),
                    rateEnvironment("KAFKA_RATE", DEFAULT_KAFKA_RATE),
                    rateEnvironment("REST_RATE", DEFAULT_REST_RATE)
            );
        }

        private String accessToken() {
            if (restRate <= 0) {
                return "";
            }
            return requestAccessToken(keycloakTokenUrl, username, password);
        }
    }

    private static String environment(String name, String defaultValue) {
        return System.getenv().getOrDefault(name, defaultValue);
    }

    private static int integerEnvironment(String name, int defaultValue) {
        return Integer.parseInt(environment(name, Integer.toString(defaultValue)));
    }

    private static double rateEnvironment(String name, double defaultValue) {
        return Double.parseDouble(environment(name, Double.toString(defaultValue)));
    }
}
