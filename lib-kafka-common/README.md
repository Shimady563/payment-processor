# Kafka common library

Library that aggregates common classes for creating per integration Kafka configurations.
Allows for easy integration configuration with fine-grained control over the message processing.

## Features

- Base Kafka listener class that supports message serialization, validation and
  processing [KafkaMessageListener.java](src/main/java/com/shimady/kafka/common/consumer/KafkaMessageListener.java).
- Two default consumer Idempotency strategies with ability to create custom implementing IdempotencyStrategy interface.
- Support for Exponential backoff out of the box with ability to define Dead Letter Topic.
- Base interface for message processing
  service [MessageProcessingIntegrationService.java](src/main/java/com/shimady/kafka/common/consumer/MessageProcessingIntegrationService.java).
- Basic serialization and bean validation classes with exception translation.
- Configuration support using helper
  methods [KafkaConfigUtil.java](src/main/java/com/shimady/kafka/common/config/KafkaConfigUtil.java).
- Easy configuration using custom properties. Properties example is located
  in [integrations-example.yaml](integrations-example.yaml) file.

## How to use

You can configure both consumer and producer for every integration or just one of them.

### Configure consumer

- Create implementation
  of [MessageProcessingIntegrationService.java](src/main/java/com/shimady/kafka/common/consumer/MessageProcessingIntegrationService.java).
- Create configuration properties class with bootstrapServers
  and [ConsumerProperties.java](src/main/java/com/shimady/kafka/common/config/ConsumerProperties.java) fields.
- Define`KafkMessageListener` Bean using integration service implementation.
- Define `ConcurrentMessageListenerContainer` Bean using one of the helper methods from `KafkaConfigUtil`:
    - createListenerContainer() for container with no DLT
    - createRecoveringListenerContainer() for container with DLT (requires additional producer config, see next chapter)

### Configure producer

- Create configuration properties class with bootstrapServers
  and [ProducerProperties.java](src/main/java/com/shimady/kafka/common/config/ProducerProperties.java) fields.
- Create `KafkaTemplate` Bean with factory created by createProducerFactory() helper method from `KafkaConfigUtil`.