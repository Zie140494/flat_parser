package com.flatparser.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flatparser.config.ParserProperties;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.SourceSite;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class DomClickParser implements ListingParser {

    private static final Logger log = LoggerFactory.getLogger(DomClickParser.class);
    private static final String WAIT_SELECTOR = "[data-e2e-id='product-snippet'], a[href*='/card/sale__flat__']";
    private static final Pattern ID_FROM_URL = Pattern.compile("sale__flat__(\\d+)");
    private static final Pattern NUMERIC_TAIL_ID = Pattern.compile("/(\\d{6,})(?:\\?|$)");

    private final ParserProperties.DomClickProperties config;
    private final ObjectMapper objectMapper;

    public DomClickParser(ParserProperties parserProperties, ObjectMapper objectMapper) {
        this.config = parserProperties.getSources().getDomclick();
        this.objectMapper = objectMapper;
    }

    @Override
    public SourceSite getSource() {
        return SourceSite.DOMCLICK;
    }

    @Override
    public boolean isEnabled() {
        return config.isEnabled();
    }

    @Override
    public List<ParsedListing> parse(SearchQuery query, PlaywrightBrowserService.BrowserSession session) {
        String url = buildSearchUrl(query);
        String html = session.fetchRenderedHtml(getSource(), url, WAIT_SELECTOR);
        List<ParsedListing> listings = parseHtml(html, query.street());
        log.info("[ДомКлик] Найдено объявлений после фильтрации по улице '{}': {}", query.street(), listings.size());
        return listings;
    }

    public String buildSearchUrl(SearchQuery query) {
        if (config.getSearchUrl() != null && !config.getSearchUrl().isBlank()) {
            return config.getSearchUrl().trim();
        }
        String base = trimTrailingSlash(config.getBaseUrl());
        String encodedQuery = URLEncoder.encode(query.city() + " " + query.street(), StandardCharsets.UTF_8);
        return base + "/search?deal_type=sale&category=living&offer_type=flat&aids="
                + "&sub_region=" + URLEncoder.encode(config.getCitySlug().trim(), StandardCharsets.UTF_8)
                + "&address=" + encodedQuery;
    }

    public List<ParsedListing> parseHtml(String html, String streetFilter) {
        if (html == null || html.isBlank()) {
            return List.of();
        }
        Document doc = Jsoup.parse(html, config.getBaseUrl());
        Map<String, ParsedListing> result = new LinkedHashMap<>();

        // 1. Основной способ: разбор DOM-карточек объявлений
        Elements cards = doc.select("[data-e2e-id='product-snippet'], [data-test='product-snippet']");
        if (cards.isEmpty()) {
            cards = doc.select("div[class*='snippet']:has(a[href*='/card/'])");
        }
        for (Element card : cards) {
            parseCard(card, streetFilter).ifPresent(item -> result.putIfAbsent(item.externalId(), item));
        }

        // 2. Fallback: разбор JSON-LD, если селекторы верстки изменились
        if (result.isEmpty()) {
            for (ParsedListing item : parseJsonLd(doc, streetFilter)) {
                result.putIfAbsent(item.externalId(), item);
            }
        }

        return new ArrayList<>(result.values());
    }

    private Optional<ParsedListing> parseCard(Element card, String streetFilter) {
        Element link = card.selectFirst("a[href*='/card/'], a[data-e2e-id='product-snippet-link']");
        if (link == null) {
            return Optional.empty();
        }

        String url = TextMatchingUtils.absoluteUrl(config.getBaseUrl(), link.attr("href"));
        if (url.isBlank()) {
            return Optional.empty();
        }

        String title = extractTitle(card, link);
        String priceRaw = extractPriceRaw(card);
        Optional<BigDecimal> priceOpt = PriceParser.parsePrice(priceRaw);
        if (priceOpt.isEmpty()) {
            return Optional.empty();
        }

        String address = extractAddress(card);
        if (!TextMatchingUtils.matchesStreet(streetFilter, address, title)) {
            return Optional.empty();
        }

        String externalId = extractExternalId(url);
        Double areaSqm = PriceParser.parseAreaSqm(title).orElse(null);
        Integer rooms = PriceParser.parseRooms(title).orElse(null);

        return Optional.of(new ParsedListing(
                SourceSite.DOMCLICK,
                externalId,
                title,
                address,
                url,
                priceOpt.get(),
                areaSqm,
                rooms
        ));
    }

    private List<ParsedListing> parseJsonLd(Document doc, String streetFilter) {
        List<ParsedListing> parsed = new ArrayList<>();
        Elements scripts = doc.select("script[type='application/ld+json']");
        for (Element script : scripts) {
            String json = script.data();
            if (json.isBlank()) {
                continue;
            }
            try {
                JsonNode root = objectMapper.readTree(json);
                collectJsonLdOffers(root, streetFilter, parsed);
            } catch (Exception e) {
                log.debug("[ДомКлик] Не удалось распарсить JSON-LD блок: {}", e.getMessage());
            }
        }
        return parsed;
    }

    private void collectJsonLdOffers(JsonNode node, String streetFilter, List<ParsedListing> target) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                collectJsonLdOffers(child, streetFilter, target);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }

        if (node.has("offers")) {
            JsonNode offers = node.get("offers");
            if (offers.has("price") && node.has("url")) {
                String url = TextMatchingUtils.absoluteUrl(config.getBaseUrl(), node.path("url").asText(""));
                String title = node.path("name").asText("");
                String address = node.path("address").isTextual()
                        ? node.path("address").asText("")
                        : node.path("address").path("streetAddress").asText("");
                Optional<BigDecimal> priceOpt = PriceParser.parsePrice(offers.path("price").asText(""));

                if (!url.isBlank() && priceOpt.isPresent()
                        && TextMatchingUtils.matchesStreet(streetFilter, address, title)) {
                    target.add(new ParsedListing(
                            SourceSite.DOMCLICK,
                            extractExternalId(url),
                            title,
                            address,
                            url,
                            priceOpt.get(),
                            PriceParser.parseAreaSqm(title).orElse(null),
                            PriceParser.parseRooms(title).orElse(null)
                    ));
                }
            }
        }

        if (node.has("itemListElement")) {
            for (JsonNode element : node.get("itemListElement")) {
                collectJsonLdOffers(element.has("item") ? element.get("item") : element, streetFilter, target);
            }
        }
    }

    private String extractTitle(Element card, Element link) {
        Element titleEl = card.selectFirst("[data-e2e-id='product-snippet-title'], [data-test='product-snippet-property']");
        if (titleEl != null && !titleEl.text().isBlank()) {
            return titleEl.text().trim();
        }
        return link.text().trim();
    }

    private String extractPriceRaw(Element card) {
        Element priceEl = card.selectFirst("[data-e2e-id='product-snippet-price'], [data-test='product-snippet-price']");
        return priceEl != null ? priceEl.text().trim() : "";
    }

    private String extractAddress(Element card) {
        Element addressEl = card.selectFirst(
                "[data-e2e-id='product-snippet-address'], [data-test='product-snippet-address'], [class*='address']"
        );
        return addressEl != null ? addressEl.text().trim() : "";
    }

    private String extractExternalId(String url) {
        String id = TextMatchingUtils.extractFirstGroup(ID_FROM_URL, url);
        if (id != null) {
            return id;
        }
        String tailId = TextMatchingUtils.extractFirstGroup(NUMERIC_TAIL_ID, url);
        if (tailId != null) {
            return tailId;
        }
        return TextMatchingUtils.sha256Short(url);
    }

    private String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
