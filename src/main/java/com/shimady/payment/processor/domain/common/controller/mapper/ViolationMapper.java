package com.shimady.payment.processor.domain.common.controller.mapper;

import com.shimady.payment.processor.config.CommonMapperConfig;
import com.shimady.payment.processor.domain.common.controller.dto.ValidationError;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.validation.FieldError;

@Mapper(config = CommonMapperConfig.class)
public interface ViolationMapper {

    @Mapping(source = "propertyPath", target = "field")
    ValidationError.Violation mapConstraintViolation(ConstraintViolation<?> violation);

    @Mapping(source = "defaultMessage", target = "message")
    ValidationError.Violation mapFieldError(FieldError violation);

    default String mapPath(Path path) {
        return path == null ? null : path.toString();
    }
}
