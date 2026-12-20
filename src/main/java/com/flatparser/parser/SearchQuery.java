package com.flatparser.parser;

import java.math.BigDecimal;

public record SearchQuery(
        String city,
        String street,
        BigDecimal maxBudget
) {
}
