package com.flatparser.parser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextMatchingUtilsTest {

    @Test
    void matchesStreetIgnoringPrefixesAndCase() {
        assertThat(TextMatchingUtils.matchesStreet("ул. Арбат", "Москва, улица Арбат, д. 12", "")).isTrue();
        assertThat(TextMatchingUtils.matchesStreet("Арбат", "г. Москва, ул. Арбат, 10", "")).isTrue();
        assertThat(TextMatchingUtils.matchesStreet("Ленина", "Томск, пр-т Ленина, 55", "")).isTrue();
        assertThat(TextMatchingUtils.matchesStreet("Арбат", "Москва, Тверская улица, 5", "2-к квартира")).isFalse();
    }

    @Test
    void handlesYoNormalization() {
        assertThat(TextMatchingUtils.matchesStreet("Королёва", "ул. Королева, д. 7", "")).isTrue();
    }

    @Test
    void returnsTrueWhenFilterOrAddressMissing() {
        assertThat(TextMatchingUtils.matchesStreet("", "Любой адрес", "")).isTrue();
        assertThat(TextMatchingUtils.matchesStreet("Арбат", "", "")).isTrue();
    }
}
