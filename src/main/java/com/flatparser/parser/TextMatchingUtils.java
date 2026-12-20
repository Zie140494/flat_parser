package com.flatparser.parser;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextMatchingUtils {

    private static final Locale RU = new Locale("ru", "RU");
    private static final Pattern STREET_PREFIX = Pattern.compile(
            "\\b(улица|ул\\.|ул|проспект|пр-т|пр\\.|переулок|пер\\.|бульвар|бул\\.|б-р|проезд|шоссе|набережная|наб\\.|площадь|пл\\.)\\s*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private TextMatchingUtils() {
    }

    /**
     * Проверяет, соответствует ли адрес/заголовок указанной улице.
     * Если фильтр пуст или адрес не указан сайтом (например, скрыт в карточке), возвращает true.
     */
    public static boolean matchesStreet(String streetFilter, String address, String title) {
        if (streetFilter == null || streetFilter.isBlank()) {
            return true;
        }
        String normalizedFilter = normalize(streetFilter);
        if (normalizedFilter.isEmpty()) {
            return true;
        }

        String normalizedAddress = normalize(address);
        String normalizedTitle = normalize(title);

        if (normalizedAddress.isEmpty() && normalizedTitle.isEmpty()) {
            return true;
        }

        return normalizedAddress.contains(normalizedFilter) || normalizedTitle.contains(normalizedFilter);
    }

    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String lower = input.toLowerCase(RU)
                .replace('ё', 'е')
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ');
        String withoutPrefixes = STREET_PREFIX.matcher(lower).replaceAll(" ");
        return withoutPrefixes.replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static String extractFirstGroup(Pattern pattern, String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        Matcher matcher = pattern.matcher(input);
        return matcher.find() ? matcher.group(1) : null;
    }

    public static String absoluteUrl(String baseUrl, String href) {
        if (href == null || href.isBlank()) {
            return "";
        }
        String trimmed = href.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        if (trimmed.startsWith("//")) {
            return "https:" + trimmed;
        }
        String cleanBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return trimmed.startsWith("/") ? cleanBase + trimmed : cleanBase + "/" + trimmed;
    }

    public static String sha256Short(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
