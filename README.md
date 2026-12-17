# Payment Processor

A Spring Boot service that receives tasks from Kafka and processes them with a pool of workers.

## Requirements

- JDK 25
- Docker Engine with Compose
- Make

On Windows, `make` invokes `gradlew.bat`; on other systems it invokes `./gradlew`.

## Running the service

From the repository root:

```bash
make
```

That runs the default `run` target, which does three things:

1. Builds the project with Gradle.
2. Builds docker image of application.
3. Starts the local environment, including container with the application.

Other targets:

| Command             | Effect                                                             |
|---------------------|--------------------------------------------------------------------|
| `make up`           | Start the infrastructure containers                                |
| `make build` | Build the project                                   |
| `make boot-run`     | Run the application once the dependencies are already up           |
| `make run-dev`      | Build, start infrastructure, and run the application in foreground |
| `make stop`         | Stop and remove the containers and network                         |
| `make load-test`         | Run load test scenario                         |

Once application is running, these endpoints are available:

| Address                                        | Purpose                                                             |
|------------------------------------------------|---------------------------------------------------------------------|
| `http://localhost:8080/api/v1/swagger-ui.html` | OpenAPI (Swagger) UI                                                |
| `http://localhost:8081`                        | Keycloak (admin console; login `keycloak_admin` / `keycloak_admin`) |
| `http://localhost:8082`                        | Kafka UI (requires `kafka-ui` service from docker-compose)          |
| `http://localhost:3000`                        | Grafana / OTel LGTM (requires `monitoring` profile)                 |

## What the service does

- Exposes a stateless REST API under `/api/v1` with endpoints for managing tasks and users.
- Authenticates and authorizes callers with OAuth2 (JWT) via the Keycloak identity provider.
- Serves an OpenAPI (Swagger) UI and exposes Spring Actuator endpoints.
- Consumes task requests from Kafka and persists them in PostgreSQL.
- Runs tasks concurrently in a worker pool, tracking their state in the database.

## Design decisions

**Keycloak is the identity provider.** The application leaves user management to Keycloak, which
provides a stateless, JWT-based authentication flow out of the box — a good fit for a microservice
architecture. Keycloak was also chosen as a chance to practice the Spring Security resource server
integration.

**Containers bootstrap their own defaults.** For local use, the Keycloak container imports a
`payment` realm on startup. The realm contains the `payment-processor` client and two users:
`admin` (realm role `payment_admin`, client role `admin`) and `user` (realm role `payment_user`,
client role `user`). The Postgres container runs an init script that creates separate databases for
Keycloak (`keycloak`) and the application (`payment`), plus a dedicated role with just the
permissions each one needs and a login user holding that role: `keycloak_user` and `payment_user`
respectively (the application database also gets a `payment` schema). The Kafka container runs script
that creates predefined topics: `tasks-in` and `tasks-in-dlt` with 5 partitions and replication factor = 1.

**Application properties are split into modules.** The properties live in several files that are
imported from `application.yaml`. Grouping related settings into their own files makes each area
easier to find and edit.

**Permissions are an application enum.** The `security.jwt.auth.converter.roles-to-permissions`
property maps Keycloak role strings onto the `UserPermissions` enum; controllers authorize against
those permission names.

**Kafka infrastructure in separate library.** Common classes for working with Kafka are moved into separate library for
convenience and reusing (in other projects).

**Programmatic Kafka listener.** Kafka listener is configured programmatically instead of using annotations, because it
gives more control over the flow of message processing (manual serialization, validation, idempotency logic). It also
gives the ability to have standardized handling for Kafka integrations.

**Kafka consumer idempotency using Jdbc.** Consumer idempotency is achieved using inbox table where processed messages
unique identifiers are stored together with topic and listener name that processed this message. Usage of idempotency
strategy interface help override this behavior, for example, if idempotency is not needed or different implementation
required.

**Exponential consumer retry backoff.** Consumer configured with exponential retry backoff with serialization and
validation errors set as non retryable to help lower the pressure on application when some processing errors occur under
the load (potential errors include database conflicts).

**Tasks are processed in a fixed-size thread pool.** All tasks are processed using a thread pool with a fixed number of
threads. Each worker continuously looks for tasks that are ready for processing. It acquires a task in a short
transaction and then processes it, updating its progress in separate short transactions. For now, the workload is
simulated using `Thread.sleep()`, but in the future, it will be replaced with external API calls. Short transactions
allow these calls to be performed without holding database locks or keeping database
transactions open for long periods without performing any database operations. Each worker leases a task for a fixed
period of time. If a worker hangs and cannot renew its lease, the task is
considered timed out and rescheduled. Each task has a fixed number of execution attempts. Progress updates are performed
in such a way that a worker cannot update a task after its lease has expired and the task has become available for
processing again.

**Optimistic locking for tasks.** Optimistic locking was chosen over explicit locking because contention for tasks is
not expected to be high, and retrying task acquisition is inexpensive.
However, explicit locking is also a valid approach for this scenario. I would consider it if we introduce batch
processing, deploy a large number of pods in production, or observe high contention and frequent retry failures.

**Task API.** Task search is implemented through a single endpoint that accepts either or both `id` and `messageId`,
rather than using a separate endpoint with `id` as a path parameter. This is because the task ID is not available
immediately after task creation. Ideally, this could be addressed by publishing task creation events through a separate
Kafka flow. Another endpoint allows rescheduling failed tasks, provided they have not exceeded the maximum number of
retry attempts.

**Instrumentation.** The application is instrumented using the OpenTelemetry Java Agent, which collects and exports
metrics, logs, and traces to the Grafana LGTM stack. This is particularly useful during development, providing a GUI for
exploring metrics, traces, logs, and profiling data. Application-level metrics and tracing are implemented using
Micrometer. Additionally, task-processing-specific metrics were introduced to track the number of successful and failed
tasks, as well as task processing and execution times.

There are still several areas for improvement. These include adding metrics to identify tasks stuck in progress and
profiling the application under real-world load to determine optimal connection pool sizes, consumer concurrency, and
replica counts. For cloud environments, additional tags are needed to distinguish metrics across different namespaces
and/or pods. Finally, `messageId` should be added as a tracing attribute to correlate Kafka consumption, task
processing, and task retrieval. Custom Grafana dashboards should also be introduced, particularly to provide better
visibility into business-related task metrics.

## Configuration

Runtime configuration properties can be set in `environment/.env`; the Makefile loads that file
automatically, so the values reach both Docker Compose and the application. The same pattern ports
well to production, especially when running on Kubernetes with Helm.

The passwords in `.env` and in the Keycloak realm import are local development credentials.

### Versions

| Variable               | Default     | Description                 |
|------------------------|-------------|-----------------------------|
| `POSTGRES_VERSION`     | `17-alpine` | Postgres image tag          |
| `KEYCLOAK_VERSION`     | `26.8`      | Keycloak image tag          |
| `KAFKA_VERSION`        | `8.1.0`     | Confluent Kafka image tag   |
| `KAFKA_UI_VERSION`     | `v0.7.2`    | Kafka UI image tag          |
| `GRAFANA_LGTM_VERSION` | `0.43.0`    | Grafana OTel LGTM image tag |

### Database

| Variable                             | Default          | Description                             |
|--------------------------------------|------------------|-----------------------------------------|
| `DB_URL`                             | `localhost:5433` | JDBC host and port                      |
| `DB_NAME`                            | `payment`        | Application database                    |
| `DB_SCHEMA`                          | `payment`        | Application schema                      |
| `DB_USERNAME`                        | `payment_user`   | Application login                       |
| `DB_PASSWORD`                        | `payment_user`   | Application password                    |
| `DB_HIKARI_RE_WRITE_BATCHED_INSERTS` | `true`           | Hikari `reWriteBatchedInserts` property |
| `DB_HIBERNATE_ORDER_INSERTS`         | `true`           | Hibernate `order_inserts`               |
| `DB_HIBERNATE_ORDER_UPDATES`         | `true`           | Hibernate `order_updates`               |
| `DB_HIBERNATE_BATCH_VERSIONED_DATA`  | `true`           | Hibernate `batch_versioned_data`        |
| `DB_JDBC_BATCH_SIZE`                 | `50`             | Default JDBC batch size                 |
| `DB_LIQUIBASE_ENABLED`               | `true`           | Liquibase on/off switch                 |

### Security

| Variable                                       | Default                                | Description                                |
|------------------------------------------------|----------------------------------------|--------------------------------------------|
| `SECURITY_KEYCLOAK_URL`                        | `http://localhost:8081/realms/payment` | JWT issuer                                 |
| `SECURITY_KEYCLOAK_CLIENT_RESOURCE_ID`         | `payment-processor`                    | Client whose roles are read from the token |
| `SECURITY_KEYCLOAK_CLIENT_PRINCIPAL_ATTRIBUTE` | `preferred_username`                   | Token claim used as the username           |
| `SECURITY_WHITELIST`                           | Swagger and Actuator paths             | Paths that skip authentication             |
| `SECURITY_ALLOWED_ORIGINS`                     | `http://localhost:8080`                | Allowed CORS origins                       |

### Task Kafka integration

| Variable                                        | Default             | Description                       |
|-------------------------------------------------|---------------------|-----------------------------------|
| `INTEGRATIONS_TASK_ENABLED`                     | `true`              | Task integration on/off switch    |
| `INTEGRATIONS_TASK_BOOTSTRAP_SERVERS`           | `localhost:9092`    | Kafka broker address              |
| `INTEGRATIONS_TASK_CONSUMER_TOPIC`              | `tasks-in`          | Input topic                       |
| `INTEGRATIONS_TASK_CONSUMER_GROUP_ID`           | `payment-processor` | Consumer group ID                 |
| `INTEGRATIONS_TASK_CONSUMER_CONCURRENCY`        | `3`                 | Consumer concurrency              |
| `INTEGRATIONS_TASK_CONSUMER_AUTO_OFFSET_RESET`  | `earliest`          | Consumer auto offset reset policy |
| `INTEGRATIONS_TASK_CONSUMER_MAX_POLL_RECORDS`   | `500`               | Max records per poll              |
| `INTEGRATIONS_TASK_CONSUMER_DLT_NAME`           | `tasks-in-dlt`      | Dead-letter topic                 |
| `INTEGRATIONS_TASK_CONSUMER_MAX_RETRY_ATTEMPTS` | `3`                 | Retry attempts per record         |
| `INTEGRATIONS_TASK_PRODUCER_CLIENT_ID`          | `payment-processor` | Producer client ID                |

### Task execution

| Variable                              | Default | Description                                                                          |
|---------------------------------------|---------|--------------------------------------------------------------------------------------|
| `TASK_EXECUTION_ENABLED`              | `true`  | Task execution on/off switch                                                         |
| `TASK_EXECUTION_MAX_RETRY_ATTEMPTS`   | `5`     | Maximum execution attempts before a task is marked as failed                         |
| `TASK_EXECUTION_ATTEMPT_DELAY_MS`     | `5000`  | Delay between retry attempts, in milliseconds                                        |
| `TASK_EXECUTION_LEASE_FOR_SEC`        | `30`    | Task execution lease duration in seconds                                             |
| `TASK_EXECUTION_SCHEDULE_DELAY_MS`    | `1000`  | Delay between task execution scheduler runs, in milliseconds                         |
| `TASK_EXECUTION_WORKER_POOL_SIZE`     | `4`     | Maximum number of concurrent task execution workers                                  |
| `TASK_EXECUTION_WAIT_FOR_SHUTDOWN_MS` | `5000`  | Maximum time to wait for active workers during application shutdown, in milliseconds |

### Task execution timeout handler

| Variable                                   | Default | Description                                                   |
|--------------------------------------------|---------|---------------------------------------------------------------|
| `TASK_EXECUTION_TIMEOUT_SCHEDULE_DELAY_MS` | `5000`  | Delay between timed out task processing runs, in milliseconds |
| `TASK_EXECUTION_TIMEOUT_LOCK_AT_LEAST_FOR` | `PT1S`  | Minimum duration to hold the distributed scheduler lock       |
| `TASK_EXECUTION_TIMEOUT_LOCK_AT_MOST_FOR`  | `PT4S`  | Maximum duration to hold the distributed scheduler lock       |
| `TASK_EXECUTION_TIMEOUT_BATCH_SIZE`        | `100`   | Maximum number of timed-out tasks processed per batch         |

### Task execution method retry

| Variable                                  | Default | Description                                                                |
|-------------------------------------------|---------|----------------------------------------------------------------------------|
| `TASK_EXECUTION_METHOD_RETRY_MAX_RETRIES` | `2`     | Maximum number of retries when an optimistic locking failure occurs        |
| `TASK_EXECUTION_METHOD_RETRY_DELAY`       | `1000`  | Initial delay between retries, in milliseconds                             |
| `TASK_EXECUTION_METHOD_RETRY_MULTIPLIER`  | `2`     | Multiplier applied to the retry delay after each attempt                   |
| `TASK_EXECUTION_METHOD_RETRY_JITTER`      | `10`    | Random variation applied to the retry delay, reducing synchronized retries |

### API docs

| Variable                              | Default            | Description                     |
|---------------------------------------|--------------------|---------------------------------|
| `APIDOCS_ENABLED`                     | `true`             | API docs on/off switch          |
| `APIDOCS_SWAGGER_ENABLED`             | `true`             | Swagger UI on/off switch        |
| `APIDOCS_SWAGGER_DISABLE_DEFAULT_URL` | `true`             | Disable the default Swagger URL |
| `APIDOCS_SWAGGER_PATH`                | `/swagger-ui.html` | Swagger UI path                 |

### General

| Variable                     | Default               | Description                                 |
|------------------------------|-----------------------|---------------------------------------------|
| `SERVER_PORT`                | `8080`                | HTTP port                                   |
| `SERVER_BASEPATH`            | `/api/v1`             | Servlet context path                        |
| `PROFILES_INCLUDE`           | `local`               | Extra Spring profiles to include            |
| `LOGGING_LEVEL_BASEPACKAGE`  | `debug`               | Log level for the application's own classes |
| `ACTUATOR_ENDPOINTS_INCLUDE` | `health,info,metrics` | Actuator endpoints to expose                |

### Housekeeping

| Variable                           | Default             | Description                              |
|------------------------------------|---------------------|------------------------------------------|
| `HOUSEKEEPING_JOB_CRON`            | `0 0 0 * * Sat,Sun` | Cron expression for the housekeeping job |
| `HOUSEKEEPING_TASK_KEEP_DATA_DAYS` | `365`               | Number of days of task data to retain    |

## Calling the API

Request a token with a password grant against the public client:

```bash
curl -s -X POST "http://localhost:8081/realms/payment/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=payment-processor" \
  -d "username=user" \
  -d "password=user-password"
```

The `payment` realm ships with two seeded users:

| Username | Password         | Client role | Permission                                            |
|----------|------------------|-------------|-------------------------------------------------------|
| `user`   | `user-password`  | `user`      | `READ_USER_INFO`, `READ_TASK_INFO`                    |
| `admin`  | `admin-password` | `admin`     | `READ_USER_INFO`, `READ_TASK_INFO`, `RESCHEDULE_TASK` |

Requests without a valid token get a `401`, and authenticated callers without `READ_USER_INFO`
get a `403`; both use the same error body shape (`{"message": "...", "code": ...}`). In Swagger UI,
send the bearer token through the **JWT** scheme.

## Load Testing

### Configuration

The load test can be configured through the following environment variables:

- `APP_CPU_LIMIT`, `APP_MEMORY_LIMIT`, `LOAD_CPU_LIMIT`, and `LOAD_MEMORY_LIMIT` control the resource limits for the
  application and load generator.
- `LOAD_KAFKA_RATE`, `LOAD_REST_RATE`, and `LOAD_DURATION_SECONDS` control the offered load and test duration.
- Each Kafka task receives a randomly generated workload duration between 100 and 500 ms.
- Setting either traffic rate to `0` disables the corresponding traffic stream.
- The load-test credentials default to `user` / `user-password` from the local Keycloak realm and can be overridden
  using `LOAD_TEST_USERNAME` and `LOAD_TEST_PASSWORD`.

The test obtains a fresh bearer token when it starts, so no static token needs to be stored.

### Test Scenarios and Results

Load testing was performed using Gatling. The tests generated concurrent Kafka task production and REST API queries,
with a constant load of 100 messages per second (MPS) and 10 requests per second (RPS), respectively. Each test
maintained this load for 10 minutes.

The task workload was randomly generated within a 300–500 ms interval to simulate waiting for external API calls.

The testing environment was a local machine with 8 CPU cores and 32 GB of RAM. This hardware limitation should be taken
into account, especially when evaluating scenarios with higher concurrency. Application replicas and resource limits
were managed through Docker Compose. The application memory limit was set to 2 GB in all test scenarios.

**First scenario:**

- Application replicas: 3
- CPU limit per replica: 3 cores
- Thread pool executor size per replica: 4
- Kafka consumer concurrency per replica: 3
- Kafka topic partitions: 12

The results showed that Kafka consumers were able to handle the incoming load of 100 MPS successfully, with the commit
rate reaching 100 messages per second. However, task processing could not keep up with the incoming load, which was
expected given the limited number of available workers (12 in total).

Metrics showed an average task processing rate of approximately 15 tasks per second. CPU and resource utilization were
also monitored. The REST API load was handled without noticeable problems or conflicts.

**Second scenario:**

- Application replicas: 4
- CPU limit per replica: 4 cores
- Thread pool executor size per replica: 10
- Kafka consumer concurrency per replica: 4
- Kafka topic partitions: 20

Task execution throughput improved to approximately 35 tasks per second. However, the performance increase was not
proportional to the increase in available resources.

There are two main reasons for this:

1. **Hardware limitations.** With 40 workers potentially executing tasks simultaneously, the local machine's hardware
   may have become a bottleneck.
2. **Optimistic locking contention.** A significant number of optimistic locking exceptions occurred during the test,
   with multiple operations exhausting their retry attempts. This is not ideal, especially considering that 40 workers
   is still a relatively modest level of concurrency for a high-load system.

The second observation suggests that optimistic locking might not be the best strategy for this service under higher
concurrency. A pessimistic locking approach using `SKIP LOCKED` could be worth considering when working with a larger
number of workers.

According to the collected metrics, CPU and memory utilization remained relatively low, with heap utilization around
30%. Garbage collection pauses were also measured in milliseconds. This was expected given that the simulated workload
primarily involved threads waiting for external operations rather than performing CPU-intensive work.

After several iterations of both test scenarios, no failed or indefinitely stuck tasks were observed. This indicates
that the application maintained data consistency under the tested conditions. During one of the test runs, the
application services were also stopped for approximately one minute to verify timeout-based task recovery. Rescheduling
of timed-out tasks worked as expected.

### Conclusions and Limitations

For tasks involving external API or database calls (I/O-bound operations), virtual threads could be considered to avoid
occupying platform threads while waiting for external operations to complete. For CPU-intensive workloads, the
traditional thread-per-task model remains relevant, as virtual threads are not expected to provide a performance
improvement in this scenario.

It is important to emphasize that these load tests are preliminary and should not be considered representative of
production performance. Proper load testing should be performed in an environment that reflects the actual production
infrastructure, resource allocation, and expected workload.

There are also several limitations to the current tests:

- Test duration was relatively short (10 minutes).
- No stress testing or spike testing scenarios were performed.
- The database was not pre-populated with production-like amounts of data.
- JVM warm-up should be performed before collecting representative performance results.

The load testing implementation is available in the `load-test` branch.