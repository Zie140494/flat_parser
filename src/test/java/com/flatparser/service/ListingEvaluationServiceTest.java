package com.flatparser.service;

import com.flatparser.model.Listing;
import com.flatparser.model.NotificationEvent;
import com.flatparser.model.NotificationReason;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.PricePoint;
import com.flatparser.model.SourceSite;
import com.flatparser.notification.NotificationService;
import com.flatparser.parser.SearchQuery;
import com.flatparser.repository.ListingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingEvaluationServiceTest {

    @Mock
    private ListingRepository listingRepository;

    @Mock
    private NotificationService notificationService;

    private ListingEvaluationService service;
    private SearchQuery query;
    private Instant now;

    @BeforeEach
    void setUp() {
        now = Instant.parse("2026-12-20T12:00:00Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new ListingEvaluationService(listingRepository, notificationService, clock);
        query = new SearchQuery("Москва", "Арбат", new BigDecimal("15000000"));
        when(listingRepository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void notifiesOnNewAffordableListing() {
        ParsedListing parsed = new ParsedListing(
                SourceSite.AVITO, "100", "2-к. квартира, 50 м²", "ул. Арбат, 1",
                "https://www.avito.ru/100", new BigDecimal("14000000"), 50.0, 2
        );
        when(listingRepository.findBySourceAndExternalId(SourceSite.AVITO, "100"))
                .thenReturn(Optional.empty());

        EvaluationResult result = service.evaluateAndSave(List.of(parsed), query);

        assertThat(result.newListings()).isEqualTo(1);
        assertThat(result.notificationsSent()).isEqualTo(1);

        ArgumentCaptor<NotificationEvent> eventCaptor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notificationService).notify(eventCaptor.capture());
        assertThat(eventCaptor.getValue().reason()).isEqualTo(NotificationReason.NEW_LISTING);
        assertThat(eventCaptor.getValue().listing().getPrice()).isEqualByComparingTo("14000000");
        assertThat(eventCaptor.getValue().listing().getLastNotifiedPrice()).isEqualByComparingTo("14000000");
    }

    @Test
    void doesNotNotifyOnNewListingAboveBudget() {
        ParsedListing parsed = new ParsedListing(
                SourceSite.CIAN, "200", "3-к. квартира, 80 м²", "ул. Арбат, 2",
                "https://www.cian.ru/sale/flat/200/", new BigDecimal("16500000"), 80.0, 3
        );
        when(listingRepository.findBySourceAndExternalId(SourceSite.CIAN, "200"))
                .thenReturn(Optional.empty());

        EvaluationResult result = service.evaluateAndSave(List.of(parsed), query);

        assertThat(result.newListings()).isEqualTo(1);
        assertThat(result.notificationsSent()).isEqualTo(0);
        verify(notificationService, never()).notify(any());
    }

    @Test
    void notifiesWhenPriceDropsIntoBudget() {
        Listing existing = new Listing();
        existing.setSource(SourceSite.DOMCLICK);
        existing.setExternalId("300");
        existing.setPrice(new BigDecimal("16000000"));
        existing.getPriceHistory().add(new PricePoint(new BigDecimal("16000000"), now.minusSeconds(1800)));

        ParsedListing updated = new ParsedListing(
                SourceSite.DOMCLICK, "300", "2-к. квартира, 55 м²", "ул. Арбат, 3",
                "https://domclick.ru/card/sale__flat__300", new BigDecimal("14900000"), 55.0, 2
        );
        when(listingRepository.findBySourceAndExternalId(SourceSite.DOMCLICK, "300"))
                .thenReturn(Optional.of(existing));

        EvaluationResult result = service.evaluateAndSave(List.of(updated), query);

        assertThat(result.newListings()).isEqualTo(0);
        assertThat(result.priceChanges()).isEqualTo(1);
        assertThat(result.notificationsSent()).isEqualTo(1);
        assertThat(existing.getPriceHistory()).hasSize(2);

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notificationService).notify(captor.capture());
        assertThat(captor.getValue().reason()).isEqualTo(NotificationReason.PRICE_DROP);
        assertThat(captor.getValue().previousPrice()).isEqualByComparingTo("16000000");
    }

    @Test
    void doesNotSpamOnUnchangedOrBounceBackPrice() {
        Listing existing = new Listing();
        existing.setSource(SourceSite.AVITO);
        existing.setExternalId("400");
        existing.setPrice(new BigDecimal("15200000"));
        existing.setLastNotifiedPrice(new BigDecimal("14500000"));

        ParsedListing bounceBack = new ParsedListing(
                SourceSite.AVITO, "400", "2-к. квартира", "ул. Арбат, 4",
                "https://www.avito.ru/400", new BigDecimal("14800000"), 50.0, 2
        );
        when(listingRepository.findBySourceAndExternalId(SourceSite.AVITO, "400"))
                .thenReturn(Optional.of(existing));

        EvaluationResult result = service.evaluateAndSave(List.of(bounceBack), query);

        assertThat(result.priceChanges()).isEqualTo(1);
        assertThat(result.notificationsSent()).isEqualTo(0);
        verify(notificationService, never()).notify(any());
    }

    @Test
    void deduplicatesAndSkipsInvalidListingsInBatch() {
        ParsedListing valid1 = new ParsedListing(
                SourceSite.AVITO, "500", "1-к. квартира", "ул. Арбат, 5",
                "https://www.avito.ru/500", new BigDecimal("12000000"), 35.0, 1
        );
        ParsedListing duplicate = new ParsedListing(
                SourceSite.AVITO, "500", "1-к. квартира", "ул. Арбат, 5",
                "https://www.avito.ru/500", new BigDecimal("12000000"), 35.0, 1
        );
        ParsedListing invalid = new ParsedListing(
                SourceSite.AVITO, "501", "Broken", "ул. Арбат, 5",
                "https://www.avito.ru/501", BigDecimal.ZERO, 35.0, 1
        );
        when(listingRepository.findBySourceAndExternalId(SourceSite.AVITO, "500"))
                .thenReturn(Optional.empty());

        EvaluationResult result = service.evaluateAndSave(List.of(valid1, duplicate, invalid), query);

        assertThat(result.processed()).isEqualTo(1);
        assertThat(result.skippedInvalid()).isEqualTo(1);
        assertThat(result.notificationsSent()).isEqualTo(1);
        verify(notificationService, times(1)).notify(any());
    }
}
