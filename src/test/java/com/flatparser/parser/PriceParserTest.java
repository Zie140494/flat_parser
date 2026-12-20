package com.flatparser.parser;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PriceParserTest {

    @Test
    void parsesStandardRussianPrices() {
        assertThat(PriceParser.parsePrice("12 500 000 ₽")).contains(new BigDecimal("12500000"));
        assertThat(PriceParser.parsePrice("12\u00A0500\u00A0000 руб.")).contains(new BigDecimal("12500000"));
        assertThat(PriceParser.parsePrice("9\u202F850\u202F000 ₽")).contains(new BigDecimal("9850000"));
        assertThat(PriceParser.parsePrice("15000000")).contains(new BigDecimal("15000000"));
    }

    @Test
    void parsesShortNotationPrices() {
        assertThat(PriceParser.parsePrice("14,5 млн ₽")).contains(new BigDecimal("14500000"));
        assertThat(PriceParser.parsePrice("8.2 млн")).contains(new BigDecimal("8200000"));
        assertThat(PriceParser.parsePrice("9 500 тыс. ₽")).contains(new BigDecimal("9500000"));
        assertThat(PriceParser.parsePrice("950 тыс. ₽")).contains(new BigDecimal("950000"));
    }

    @Test
    void returnsEmptyForInvalidPrices() {
        assertThat(PriceParser.parsePrice(null)).isEmpty();
        assertThat(PriceParser.parsePrice("")).isEmpty();
        assertThat(PriceParser.parsePrice("Договорная")).isEmpty();
        assertThat(PriceParser.parsePrice("0 ₽")).isEmpty();
    }

    @Test
    void parsesAreaAndRooms() {
        assertThat(PriceParser.parseAreaSqm("2-к. квартира, 54,3 м², 5/9 эт.")).contains(54.3);
        assertThat(PriceParser.parseRooms("2-к. квартира, 54,3 м², 5/9 эт.")).contains(2);
        assertThat(PriceParser.parseRooms("3-комн. кв., 78 м²")).contains(3);
        assertThat(PriceParser.parseRooms("Студия, 28 м²")).contains(0);
    }
}
