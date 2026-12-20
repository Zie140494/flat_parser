package com.flatparser.model;

import java.math.BigDecimal;

public record ParsedListing(
        SourceSite source,
        String externalId,
        String title,
        String address,
        String url,
        BigDecimal price,
        Double areaSqm,
        Integer rooms
) {
}
