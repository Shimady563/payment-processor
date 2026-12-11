package com.shimady.payment.processor.domain.common.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Validation error details")
public record ValidationError(
        @Schema(description = "List of violations")
        List<Violation> violations,

        @Schema(description = "HTTP status code", example = "404",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int code
) {

    public static ValidationError of(List<Violation> violations, int code) {
        return new ValidationError(violations, code);
    }

    public record Violation(String field, String message) {
    }
}
