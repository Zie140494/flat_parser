package com.flatparser.parser;

import com.flatparser.config.ParserProperties;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.SourceSite;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AvitoParserTest {

    @Test
    void parsesMatchingCardsAndFiltersOtherStreets() {
        ParserProperties properties = new ParserProperties();
        AvitoParser parser = new AvitoParser(properties);

        String html = """
                <html><body>
                  <div data-marker="item" data-item-id="1234567890">
                    <a data-marker="item-title" href="/moskva/kvartiry/2-k_kvartira_54_m_1234567890">2-к. квартира, 54,5 м², 4/9 эт.</a>
                    <meta itemprop="price" content="14200000"/>
                    <div data-marker="item-address">Москва, ул. Арбат, 10</div>
                  </div>
                  <div data-marker="item" data-item-id="9876543210">
                    <a data-marker="item-title" href="/moskva/kvartiry/1-k_kvartira_35_m_9876543210">1-к. квартира, 35 м², 2/5 эт.</a>
                    <span data-marker="item-price">11 000 000 ₽</span>
                    <div data-marker="item-address">Москва, Тверская улица, 3</div>
                  </div>
                </body></html>
                """;

        List<ParsedListing> result = parser.parseHtml(html, "Арбат");

        assertThat(result).hasSize(1);
        ParsedListing item = result.get(0);
        assertThat(item.source()).isEqualTo(SourceSite.AVITO);
        assertThat(item.externalId()).isEqualTo("1234567890");
        assertThat(item.price()).isEqualByComparingTo("14200000");
        assertThat(item.rooms()).isEqualTo(2);
        assertThat(item.areaSqm()).isEqualTo(54.5);
        assertThat(item.url()).isEqualTo("https://www.avito.ru/moskva/kvartiry/2-k_kvartira_54_m_1234567890");
    }

    @Test
    void usesSearchUrlOverrideWhenConfigured() {
        ParserProperties properties = new ParserProperties();
        properties.getSources().getAvito().setSearchUrl("https://www.avito.ru/custom/url");
        AvitoParser parser = new AvitoParser(properties);

        String url = parser.buildSearchUrl(new SearchQuery("Москва", "Арбат", BigDecimal.valueOf(15_000_000)));
        assertThat(url).isEqualTo("https://www.avito.ru/custom/url");
    }
}
