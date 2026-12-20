package com.flatparser.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flatparser.config.ParserProperties;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.SourceSite;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DomClickParserTest {

    @Test
    void parsesDomClickSnippetCards() {
        ParserProperties properties = new ParserProperties();
        DomClickParser parser = new DomClickParser(properties, new ObjectMapper());

        String html = """
                <html><body>
                  <div data-e2e-id="product-snippet">
                    <a data-e2e-id="product-snippet-link" href="/card/sale__flat__2012345678">
                      <span data-e2e-id="product-snippet-title">Студия, 27,5 м²</span>
                    </a>
                    <span data-e2e-id="product-snippet-price">10 450 000 ₽</span>
                    <div data-e2e-id="product-snippet-address">Москва, улица Арбат, 18</div>
                  </div>
                </body></html>
                """;

        List<ParsedListing> result = parser.parseHtml(html, "Арбат");

        assertThat(result).hasSize(1);
        ParsedListing item = result.get(0);
        assertThat(item.source()).isEqualTo(SourceSite.DOMCLICK);
        assertThat(item.externalId()).isEqualTo("2012345678");
        assertThat(item.price()).isEqualByComparingTo("10450000");
        assertThat(item.rooms()).isEqualTo(0);
        assertThat(item.areaSqm()).isEqualTo(27.5);
        assertThat(item.url()).isEqualTo("https://domclick.ru/card/sale__flat__2012345678");
    }

    @Test
    void fallsBackToJsonLdWhenDomSelectorsMissing() {
        ParserProperties properties = new ParserProperties();
        DomClickParser parser = new DomClickParser(properties, new ObjectMapper());

        String html = """
                <html><head>
                  <script type="application/ld+json">
                  {
                    "@type": "ItemList",
                    "itemListElement": [
                      {
                        "item": {
                          "name": "2-к. квартира, 50 м²",
                          "url": "https://domclick.ru/card/sale__flat__2055555555",
                          "address": { "streetAddress": "ул. Арбат, 5" },
                          "offers": { "price": 14800000 }
                        }
                      }
                    ]
                  }
                  </script>
                </head><body></body></html>
                """;

        List<ParsedListing> result = parser.parseHtml(html, "Арбат");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).externalId()).isEqualTo("2055555555");
        assertThat(result.get(0).price()).isEqualByComparingTo("14800000");
    }
}
