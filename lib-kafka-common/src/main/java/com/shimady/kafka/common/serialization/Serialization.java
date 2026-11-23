package com.shimady.kafka.common.serialization;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
public enum Serialization implements SerializationService {

    JSON {
        private static final JsonMapper JSON_MAPPER = JsonMapper.builder()
                .build();

        @Override
        public <T> String serialize(T object) {
            try {
                return JSON_MAPPER.writeValueAsString(object);
            } catch (JacksonException e) {
                log.debug("Error while serializing object: ", e);
                throw new SerializationException(e);
            }
        }

        @Override
        public <T> T deserialize(String value, Class<T> tClass) {
            try {
                return JSON_MAPPER.readValue(value, tClass);
            } catch (JacksonException e) {
                log.debug("Error while deserializing object: ", e);
                throw new SerializationException(e);
            }
        }
    }
}
