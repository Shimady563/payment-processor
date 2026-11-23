# Kafka Common Library

A library for Spring projects providing reusable Kafka infrastructure components for building reliable, idempotent
message processing integrations. Designed for use as a dependency in microservices that consume and produce Kafka
messages.

## How to use

You can configure both consumer and producer for every integration or just one of them.

### Configure consumer

- Create implementation
  of [MessageProcessingIntegrationService.java](src/main/java/com/shimady/kafka/common/consumer/MessageProcessingIntegrationService.java).
- Create configuration properties class with bootstrapServers
  and [ConsumerProperties.java](src/main/java/com/shimady/kafka/common/config/ConsumerProperties.java) fields.
- Define [KafkaMessageListener.java](src/main/java/com/shimady/kafka/common/consumer/KafkaMessageListener.java) Bean using integration service implementation.
- Define `ConcurrentMessageListenerContainer` Bean using one of the helper methods from [KafkaConfigUtil.java](src/main/java/com/shimady/kafka/common/config/KafkaConfigUtil.java):
    - createListenerContainer() for container with no DLT
    - createRecoveringListenerContainer() for container with DLT (requires additional producer config, see next chapter)

### Configure producer

- Create configuration properties class with bootstrapServers
  and [ProducerProperties.java](src/main/java/com/shimady/kafka/common/config/ProducerProperties.java) fields.
- Create `KafkaTemplate` Bean with factory created by createProducerFactory() helper method from `KafkaConfigUtil`.

## Features

### Message Listener

A Spring `AcknowledgingMessageListener<String, String>` that handles the full message processing pipeline:

- **Deserialization** — JSON deserialization via `Serialization.JSON` (Jackson)
- **Key validation** — Ensures the Kafka record key matches `messageId` in the payload
- **Idempotency** — Uses `IdempotencyStrategy` to prevent duplicate processing
- **Validation** — Applies `jakarta.validation` constraints on the deserialized message
- **Processing** — Delegates to your `MessageProcessingIntegrationService`
- **Acknowledgment** — Manually ACKs the message after successful processing
- **Transaction safety** — All steps run within a `TransactionTemplate`

### Idempotency Strategies

| Strategy                  | Use Case                                                  |
|---------------------------|-----------------------------------------------------------|
| `JdbcIdempotencyStrategy` | Uses inbox database table insert for atomic deduplication |
| `NoOpIdempotencyStrategy` | Testing / or no idempotency required                      |

Default idempotency table is provided using liquibase changelogs. See [changelog](src/main/resources/db/changelog).

### Configuration

Static factory methods for creating Spring specific Kafka classes:

- `KafkaConfigUtil.createListenerContainer()` - simple concurrent listener container without DLT
  `KafkaConfigUtil.createRecoveringListenerContainer()` - concurrent listener container, that includes DLT
- `KafkaConfigUtil.createProducerFactory()` - producer factory

The recovering container configures:

- **Exponential backoff** with configurable retries and non retryable exceptions that are thrown on serialization and
  validation errors
- **Dead Letter Topic** for permanently failed messages

## Configuration Properties

Example of properties setup [integrations-example.yaml](src/main/resources/integrations-example.yaml).