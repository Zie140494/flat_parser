package com.flatparser.parser;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PriceParser {

    private static final Pattern MILLION_PATTERN =
            Pattern.compile("(\\d(?:[\\d\\s]*\\d)?(?:[.,]\\d+)?)\\s*млн", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern THOUSAND_PATTERN =
            Pattern.compile("(\\d(?:[\\d\\s]*\\d)?(?:[.,]\\d+)?)\\s*тыс", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PLAIN_NUMBER_PATTERN =
            Pattern.compile("(\\d[\\d\\s]*\\d|\\d)");

    private static final Pattern AREA_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(?:м²|м2|кв\\.?\\s*м)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ROOMS_PATTERN =
            Pattern.compile("(\\d+)\\s*-?\\s*(?:к\\.|комн\\.?|комнатн)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern STUDIO_PATTERN =
            Pattern.compile("студи", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private PriceParser() {
    }

    /**
     * Парсит цену в рублях из строк вида:
     * "12 500 000 ₽", "12\u00A0500\u00A0000 руб.", "14,5 млн ₽", "8 900 тыс. ₽".
     */
    public static Optional<BigDecimal> parsePrice(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }

        String normalized = raw
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .replace('\u2009', ' ')
                .trim();

        Matcher millionMatcher = MILLION_PATTERN.matcher(normalized);
        if (millionMatcher.find()) {
            BigDecimal value = parseDecimal(millionMatcher.group(1));
            return positive(value.multiply(BigDecimal.valueOf(1_000_000)).setScale(0, RoundingMode.HALF_UP));
        }

        Matcher thousandMatcher = THOUSAND_PATTERN.matcher(normalized);
        if (thousandMatcher.find()) {
            BigDecimal value = parseDecimal(thousandMatcher.group(1));
            return positive(value.multiply(BigDecimal.valueOf(1_000)).setScale(0, RoundingMode.HALF_UP));
        }

        Matcher plainMatcher = PLAIN_NUMBER_PATTERN.matcher(normalized);
        if (plainMatcher.find()) {
            String digits = plainMatcher.group(1).replaceAll("\\s+", "");
            if (digits.isEmpty()) {
                return Optional.empty();
            }
            try {
                return positive(new BigDecimal(digits));
            } catch (NumberFormatException ignored) {
                return Optional.empty();
            }
        }

        return Optional.empty();
    }

    public static Optional<Double> parseAreaSqm(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = AREA_PATTERN.matcher(text.replace('\u00A0', ' '));
        if (matcher.find()) {
            try {
                double area = Double.parseDouble(matcher.group(1).replace(',', '.'));
                return area > 0 ? Optional.of(area) : Optional.empty();
            } catch (NumberFormatException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * Возвращает количество комнат. Для студий возвращает 0.
     */
    public static Optional<Integer> parseRooms(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        if (STUDIO_PATTERN.matcher(text).find()) {
            return Optional.of(0);
        }
        Matcher matcher = ROOMS_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                int rooms = Integer.parseInt(matcher.group(1));
                return rooms >= 0 ? Optional.of(rooms) : Optional.empty();
            } catch (NumberFormatException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private static BigDecimal parseDecimal(String number) {
        return new BigDecimal(number.replaceAll("\\s+", "").replace(',', '.'));
    }

    private static Optional<BigDecimal> positive(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) > 0 ? Optional.of(value) : Optional.empty();
    }
}
