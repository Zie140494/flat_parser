package com.flatparser.parser;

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
public class AvitoParser implements ListingParser {

    private static final Logger log = LoggerFactory.getLogger(AvitoParser.class);
    private static final String WAIT_SELECTOR = "[data-marker='item'], [data-item-id]";
    private static final Pattern ID_FROM_URL = Pattern.compile("_(\\d{6,})(?:\\?|$)");

    private final ParserProperties.AvitoProperties config;

    public AvitoParser(ParserProperties parserProperties) {
        this.config = parserProperties.getSources().getAvito();
    }

    @Override
    public SourceSite getSource() {
        return SourceSite.AVITO;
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
        log.info("[Avito] Найдено объявлений после фильтрации по улице '{}': {}", query.street(), listings.size());
        return listings;
    }

    public String buildSearchUrl(SearchQuery query) {
        if (config.getSearchUrl() != null && !config.getSearchUrl().isBlank()) {
            return config.getSearchUrl().trim();
        }
        String base = trimTrailingSlash(config.getBaseUrl());
        String encodedStreet = URLEncoder.encode(query.street(), StandardCharsets.UTF_8);
        return base + "/" + config.getCitySlug().trim() + "/kvartiry/prodam?q=" + encodedStreet;
    }

    public List<ParsedListing> parseHtml(String html, String streetFilter) {
        if (html == null || html.isBlank()) {
            return List.of();
        }
        Document doc = Jsoup.parse(html, config.getBaseUrl());
        Elements cards = doc.select("[data-marker='item']");
        if (cards.isEmpty()) {
            cards = doc.select("div[data-item-id]");
        }

        Map<String, ParsedListing> result = new LinkedHashMap<>();
        for (Element card : cards) {
            parseCard(card, streetFilter).ifPresent(item -> result.putIfAbsent(item.externalId(), item));
        }
        return new ArrayList<>(result.values());
    }

    private Optional<ParsedListing> parseCard(Element card, String streetFilter) {
        Element link = card.selectFirst("a[data-marker='item-title'], a[itemprop='url']");
        if (link == null) {
            return Optional.empty();
        }

        String href = link.attr("href");
        String url = TextMatchingUtils.absoluteUrl(config.getBaseUrl(), href);
        if (url.isBlank()) {
            return Optional.empty();
        }

        String title = link.text().trim();
        if (title.isEmpty()) {
            Element titleMeta = card.selectFirst("[itemprop='name']");
            title = titleMeta != null ? titleMeta.text().trim() : "";
        }

        String priceRaw = extractPriceRaw(card);
        Optional<BigDecimal> priceOpt = PriceParser.parsePrice(priceRaw);
        if (priceOpt.isEmpty()) {
            return Optional.empty();
        }

        String address = extractAddress(card);
        if (!TextMatchingUtils.matchesStreet(streetFilter, address, title)) {
            return Optional.empty();
        }

        String externalId = extractExternalId(card, url);
        Double areaSqm = PriceParser.parseAreaSqm(title).orElse(null);
        Integer rooms = PriceParser.parseRooms(title).orElse(null);

        return Optional.of(new ParsedListing(
                SourceSite.AVITO,
                externalId,
                title,
                address,
                url,
                priceOpt.get(),
                areaSqm,
                rooms
        ));
    }

    private String extractPriceRaw(Element card) {
        Element metaPrice = card.selectFirst("meta[itemprop='price']");
        if (metaPrice != null && !metaPrice.attr("content").isBlank()) {
            return metaPrice.attr("content");
        }
        Element priceEl = card.selectFirst("[data-marker='item-price'], [itemprop='price']");
        return priceEl != null ? priceEl.text().trim() : "";
    }

    private String extractAddress(Element card) {
        Element geoEl = card.selectFirst("[data-marker='item-address'], [class*='geo-root'], [class*='geo-address']");
        if (geoEl != null && !geoEl.text().isBlank()) {
            return geoEl.text().trim();
        }
        Element locationEl = card.selectFirst("[data-marker='item-location']");
        return locationEl != null ? locationEl.text().trim() : "";
    }

    private String extractExternalId(Element card, String url) {
        String dataId = card.attr("data-item-id");
        if (!dataId.isBlank()) {
            return dataId.trim();
        }
        String fromUrl = TextMatchingUtils.extractFirstGroup(ID_FROM_URL, url);
        if (fromUrl != null) {
            return fromUrl;
        }
        return TextMatchingUtils.sha256Short(url);
    }

    private String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
