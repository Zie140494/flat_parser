package com.flatparser.service;

import com.flatparser.config.ParserProperties;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.SourceSite;
import com.flatparser.parser.ListingParser;
import com.flatparser.parser.PlaywrightBrowserService;
import com.flatparser.parser.SearchQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlatMonitoringServiceTest {

    @Mock
    private PlaywrightBrowserService browserService;

    @Mock
    private ListingEvaluationService evaluationService;

    @Test
    void continuesWithOtherSitesWhenOneParserFails() {
        ParserProperties props = new ParserProperties();
        props.setEnabled(true);
        props.setCity("Москва");
        props.setStreet("Арбат");
        props.setMaxBudget(new BigDecimal("15000000"));

        ListingParser failingParser = mock(ListingParser.class);
        when(failingParser.isEnabled()).thenReturn(true);
        when(failingParser.getSource()).thenReturn(SourceSite.AVITO);
        when(failingParser.parse(any(SearchQuery.class), any()))
                .thenThrow(new RuntimeException("captcha detected"));

        ListingParser workingParser = mock(ListingParser.class);
        when(workingParser.isEnabled()).thenReturn(true);
        when(workingParser.getSource()).thenReturn(SourceSite.CIAN);
        ParsedListing listing = new ParsedListing(
                SourceSite.CIAN, "1", "1-к. квартира", "ул. Арбат",
                "https://www.cian.ru/sale/flat/1/", new BigDecimal("13000000"), 38.0, 1
        );
        when(workingParser.parse(any(SearchQuery.class), any())).thenReturn(List.of(listing));

        PlaywrightBrowserService.BrowserSession session = mock(PlaywrightBrowserService.BrowserSession.class);
        doAnswer(inv -> {
            Consumer<PlaywrightBrowserService.BrowserSession> consumer = inv.getArgument(0);
            consumer.accept(session);
            return null;
        }).when(browserService).runWithSession(any());

        when(evaluationService.evaluateAndSave(any(), any()))
                .thenReturn(new EvaluationResult(1, 1, 0, 1, 0));

        FlatMonitoringService service = new FlatMonitoringService(
                props, List.of(failingParser, workingParser), browserService, evaluationService
        );

        service.runMonitoringCycle();

        verify(workingParser).parse(any(SearchQuery.class), any());
        verify(evaluationService).evaluateAndSave(List.of(listing), new SearchQuery("Москва", "Арбат", new BigDecimal("15000000")));
    }

    @Test
    void doesNotStartBrowserWhenMonitoringDisabled() {
        ParserProperties props = new ParserProperties();
        props.setEnabled(false);

        FlatMonitoringService service = new FlatMonitoringService(
                props, List.of(), browserService, evaluationService
        );

        service.runMonitoringCycle();

        verify(browserService, never()).runWithSession(any());
    }
}
