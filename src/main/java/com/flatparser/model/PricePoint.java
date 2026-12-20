package com.flatparser.model;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

public record PricePoint(
        @Field(targetType = FieldType.DECIMAL128) BigDecimal price,
        Instant recordedAt
) {
}
