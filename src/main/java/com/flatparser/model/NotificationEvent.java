package com.flatparser.model;

import java.math.BigDecimal;

public record NotificationEvent(
        Listing listing,
        NotificationReason reason,
        BigDecimal previousPrice,
        BigDecimal budget
) {
}
