package com.shimady.kafka.common.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import lombok.extern.slf4j.Slf4j;

import java.util.Set;

@Slf4j
public class Validator {
    private final jakarta.validation.Validator validator;

    public Validator() {
        this.validator = Validation
                .buildDefaultValidatorFactory()
                .getValidator();
    }

    public <T> void validate(T object) {
        Set<ConstraintViolation<T>> violations =
                validator.validate(object);

        if (!violations.isEmpty()) {
            ConstraintViolationException e = new ConstraintViolationException(violations);
            log.debug("Error while validating object: ", e);
            throw e;
        }
    }
}