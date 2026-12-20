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
public class CianParser implements ListingParser {

    private static final Logger log = LoggerFactory.getLogger(CianParser.class);
    private static final String WAIT_SELECTOR = "article[data-name='CardComponent'], [data-testid='offer-card']";
    private static final Pattern ID_FROM_URL = Pattern.compile("/sale/flat/(\\d+)");

    private final ParserProperties.CianProperties config;

    public CianParser(ParserProperties parserProperties) {
        this.config = parserProperties.getSources().getCian();
    }

    @Override
    public SourceSite getSource() {
        return SourceSite.CIAN;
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
        log.info("[ЦИАН] Найдено объявлений после фильтрации по улице '{}': {}", query.street(), listings.size());
        return listings;
    }

    public String buildSearchUrl(SearchQuery query) {
        if (config.getSearchUrl() != null && !config.getSearchUrl().isBlank()) {
            return config.getSearchUrl().trim();
        }
        String base = trimTrailingSlash(config.getBaseUrl());
        String encodedStreet = URLEncoder.encode(query.street(), StandardCharsets.UTF_8);
        return base + "/cat.php?deal_type=sale&engine_version=2&offer_type=flat&region="
                + config.getRegionId() + "&text=" + encodedStreet;
    }

    public List<ParsedListing> parseHtml(String html, String streetFilter) {
        if (html == null || html.isBlank()) {
            return List.of();
        }
        Document doc = Jsoup.parse(html, config.getBaseUrl());
        Elements cards = doc.select("article[data-name='CardComponent']");
        if (cards.isEmpty()) {
            cards = doc.select("[data-testid='offer-card'], [data-mark='OfferCard']");
        }

        Map<String, ParsedListing> result = new LinkedHashMap<>();
        for (Element card : cards) {
            parseCard(card, streetFilter).ifPresent(item -> result.putIfAbsent(item.externalId(), item));
        }
        return new ArrayList<>(result.values());
    }

    private Optional<ParsedListing> parseCard(Element card, String streetFilter) {
        Element link = card.selectFirst("a[href*='/sale/flat/'], [data-name='LinkArea'] a[href]");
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
                SourceSite.CIAN,
                externalId,
                title,
                address,
                url,
                priceOpt.get(),
                areaSqm,
                rooms
        ));
    }

    private String extractTitle(Element card, Element link) {
        Element titleEl = card.selectFirst("[data-mark='OfferTitle'], [data-mark='OfferSubtitle'], span[data-name='Title']");
        if (titleEl != null && !titleEl.text().isBlank()) {
            return titleEl.text().trim();
        }
        return link.text().trim();
    }

    private String extractPriceRaw(Element card) {
        Element priceEl = card.selectFirst("[data-mark='MainPrice'], [data-testid='price']");
        return priceEl != null ? priceEl.text().trim() : "";
    }

    private String extractAddress(Element card) {
        Elements geoLabels = card.select("[data-name='GeoLabel']");
        if (!geoLabels.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (Element label : geoLabels) {
                String text = label.text().trim();
                if (!text.isEmpty()) {
                    parts.add(text);
                }
            }
            if (!parts.isEmpty()) {
                return String.join(", ", parts);
            }
        }
        Element addressEl = card.selectFirst("[data-name='AddressItem'], [class*='address']");
        return addressEl != null ? addressEl.text().trim() : "";
    }

    private String extractExternalId(String url) {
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
