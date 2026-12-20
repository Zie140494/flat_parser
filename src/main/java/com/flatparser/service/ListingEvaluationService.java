package com.flatparser.service;

import com.flatparser.model.Listing;
import com.flatparser.model.NotificationEvent;
import com.flatparser.model.NotificationReason;
import com.flatparser.model.ParsedListing;
import com.flatparser.model.PricePoint;
import com.flatparser.notification.NotificationService;
import com.flatparser.parser.SearchQuery;
import com.flatparser.repository.ListingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ListingEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(ListingEvaluationService.class);

    private final ListingRepository listingRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    public ListingEvaluationService(
            ListingRepository listingRepository,
            NotificationService notificationService,
            Clock clock
    ) {
        this.listingRepository = listingRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    public EvaluationResult evaluateAndSave(List<ParsedListing> parsedListings, SearchQuery query) {
        if (parsedListings == null || parsedListings.isEmpty()) {
            return EvaluationResult.empty();
        }

        // Дедупликация в рамках одного прохода, чтобы избежать конфликтов по уникальному индексу
        Map<String, ParsedListing> uniqueListings = new LinkedHashMap<>();
        int skippedInvalid = 0;

        for (ParsedListing parsed : parsedListings) {
            if (!isValid(parsed)) {
                skippedInvalid++;
                continue;
            }
            String key = parsed.source().name() + ":" + parsed.externalId();
            uniqueListings.putIfAbsent(key, parsed);
        }

        int processed = 0;
        int newListings = 0;
        int priceChanges = 0;
        int notificationsSent = 0;
        Instant now = Instant.now(clock);

        for (ParsedListing parsed : uniqueListings.values()) {
            processed++;
            Optional<Listing> existingOpt = listingRepository.findBySourceAndExternalId(
                    parsed.source(), parsed.externalId()
            );

            if (existingOpt.isEmpty()) {
                newListings++;
                Listing listing = createNewListing(parsed, query, now);
                listing = listingRepository.save(listing);

                if (isAffordable(parsed.price(), query.maxBudget())) {
                    NotificationEvent event = new NotificationEvent(
                            listing,
                            NotificationReason.NEW_LISTING,
                            null,
                            query.maxBudget()
                    );
                    if (tryNotifyAndMark(listing, event, now)) {
                        notificationsSent++;
                    }
                }
            } else {
                Listing existing = existingOpt.get();
                BigDecimal previousPrice = existing.getPrice();
                boolean priceChanged = previousPrice == null || parsed.price().compareTo(previousPrice) != 0;
                boolean priceDropped = previousPrice != null && parsed.price().compareTo(previousPrice) < 0;

                updateExistingListing(existing, parsed, query, now, priceChanged);
                existing = listingRepository.save(existing);

                if (priceChanged) {
                    priceChanges++;
                }

                // Уведомляем только при снижении цены, попадании в бюджет и защите от повторного спама
                // при колебании цены (например 14.5M -> 15M -> 14.5M).
                if (priceDropped
                        && isAffordable(parsed.price(), query.maxBudget())
                        && isBelowLastNotified(parsed.price(), existing.getLastNotifiedPrice())) {
                    NotificationEvent event = new NotificationEvent(
                            existing,
                            NotificationReason.PRICE_DROP,
                            previousPrice,
                            query.maxBudget()
                    );
                    if (tryNotifyAndMark(existing, event, now)) {
                        notificationsSent++;
                    }
                }
            }
        }

        return new EvaluationResult(processed, newListings, priceChanges, notificationsSent, skippedInvalid);
    }

    private boolean tryNotifyAndMark(Listing listing, NotificationEvent event, Instant now) {
        try {
            notificationService.notify(event);
            listing.setLastNotifiedPrice(listing.getPrice());
            listing.setLastNotifiedAt(now);
            listingRepository.save(listing);
            return true;
        } catch (RuntimeException e) {
            log.error("Ошибка отправки уведомления для объявления {} ({}): {}",
                    listing.getSource(), listing.getExternalId(), e.getMessage(), e);
            return false;
        }
    }

    private Listing createNewListing(ParsedListing parsed, SearchQuery query, Instant now) {
        Listing listing = new Listing();
        listing.setSource(parsed.source());
        listing.setExternalId(parsed.externalId());
        listing.setCity(query.city());
        listing.setStreet(query.street());
        listing.setTitle(parsed.title());
        listing.setAddress(parsed.address());
        listing.setUrl(parsed.url());
        listing.setPrice(parsed.price());
        listing.setAreaSqm(parsed.areaSqm());
        listing.setRooms(parsed.rooms());
        listing.setFirstSeenAt(now);
        listing.setLastSeenAt(now);
        listing.setLastPriceChangedAt(now);
        listing.getPriceHistory().add(new PricePoint(parsed.price(), now));
        return listing;
    }

    private void updateExistingListing(
            Listing existing,
            ParsedListing parsed,
            SearchQuery query,
            Instant now,
            boolean priceChanged
    ) {
        existing.setCity(query.city());
        existing.setStreet(query.street());
        existing.setTitle(parsed.title());
        existing.setAddress(parsed.address());
        existing.setUrl(parsed.url());
        existing.setAreaSqm(parsed.areaSqm());
        existing.setRooms(parsed.rooms());
        existing.setLastSeenAt(now);

        if (priceChanged) {
            existing.setPrice(parsed.price());
            existing.setLastPriceChangedAt(now);
            existing.getPriceHistory().add(new PricePoint(parsed.price(), now));
        }
    }

    private boolean isValid(ParsedListing parsed) {
        if (parsed == null
                || parsed.source() == null
                || parsed.externalId() == null || parsed.externalId().isBlank()
                || parsed.url() == null || parsed.url().isBlank()
                || parsed.price() == null || parsed.price().compareTo(BigDecimal.ZERO) <= 0) {
            log.debug("Пропущено некорректное объявление: {}", parsed);
            return false;
        }
        return true;
    }

    private boolean isAffordable(BigDecimal price, BigDecimal maxBudget) {
        return price.compareTo(maxBudget) <= 0;
    }

    private boolean isBelowLastNotified(BigDecimal currentPrice, BigDecimal lastNotifiedPrice) {
        return lastNotifiedPrice == null || currentPrice.compareTo(lastNotifiedPrice) < 0;
    }
}
