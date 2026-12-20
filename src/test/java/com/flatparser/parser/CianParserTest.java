package com.flatparser.parser;

import com.flatparser.config.ParserProperties;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.SourceSite;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CianParserTest {

    @Test
    void parsesCianOfferCards() {
        ParserProperties properties = new ParserProperties();
        CianParser parser = new CianParser(properties);

        String html = """
                <html><body>
                  <article data-name="CardComponent">
                    <div data-name="LinkArea">
                      <a href="https://www.cian.ru/sale/flat/301234567/">
                        <span data-mark="OfferTitle">1-комн. квартира, 40,2 м²</span>
                      </a>
                    </div>
                    <span data-mark="MainPrice">13 900 000 ₽</span>
                    <a data-name="GeoLabel">Москва</a>
                    <a data-name="GeoLabel">ул. Арбат</a>
                    <a data-name="GeoLabel">24</a>
                  </article>
                  <article data-name="CardComponent">
                    <div data-name="LinkArea">
                      <a href="https://www.cian.ru/sale/flat/309999999/">
                        <span data-mark="OfferTitle">2-комн. квартира, 60 м²</span>
                      </a>
                    </div>
                    <span data-mark="MainPrice">18 000 000 ₽</span>
                    <a data-name="GeoLabel">Москва</a>
                    <a data-name="GeoLabel">ул. Новый Арбат</a>
                  </article>
                </body></html>
                """;

        List<ParsedListing> result = parser.parseHtml(html, "ул. Арбат");

        assertThat(result).hasSize(2);
        assertThat(result.get(0).source()).isEqualTo(SourceSite.CIAN);
        assertThat(result.get(0).externalId()).isEqualTo("301234567");
        assertThat(result.get(0).price()).isEqualByComparingTo("13900000");
        assertThat(result.get(0).rooms()).isEqualTo(1);
        assertThat(result.get(0).areaSqm()).isEqualTo(40.2);
        assertThat(result.get(0).address()).isEqualTo("Москва, ул. Арбат, 24");
    }
}
