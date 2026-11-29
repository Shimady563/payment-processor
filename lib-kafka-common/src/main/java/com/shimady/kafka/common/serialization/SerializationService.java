package com.shimady.kafka.common.serialization;

public interface SerializationService {

    <T> String serialize(T object);

    <T> T deserialize(String value, Class<T> tClass);
}
