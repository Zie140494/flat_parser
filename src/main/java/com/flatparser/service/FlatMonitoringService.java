package com.flatparser.service;

import com.flatparser.config.ParserProperties;
import com.flatparser.model.ParsedListing;
import com.flatparser.parser.ListingParser;
import com.flatparser.parser.PlaywrightBrowserService;
import com.flatparser.parser.SearchQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class FlatMonitoringService {

    private static final Logger log = LoggerFactory.getLogger(FlatMonitoringService.class);

    private final ParserProperties properties;
    private final List<ListingParser> parsers;
    private final PlaywrightBrowserService browserService;
    private final ListingEvaluationService evaluationService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public FlatMonitoringService(
            ParserProperties properties,
            List<ListingParser> parsers,
            PlaywrightBrowserService browserService,
            ListingEvaluationService evaluationService
    ) {
        this.properties = properties;
        this.parsers = parsers;
        this.browserService = browserService;
        this.evaluationService = evaluationService;
    }

    public void runMonitoringCycle() {
        if (!properties.isEnabled()) {
            log.info("Мониторинг отключён (app.parser.enabled=false)");
            return;
        }

        if (!running.compareAndSet(false, true)) {
            log.warn("Предыдущий цикл мониторинга ещё выполняется, пропускаем запуск");
            return;
        }

        try {
            List<ListingParser> activeParsers = parsers.stream()
                    .filter(ListingParser::isEnabled)
                    .toList();

            if (activeParsers.isEmpty()) {
                log.warn("Нет ни одного включённого парсера (Avito/ЦИАН/ДомКлик)");
                return;
            }

            SearchQuery query = new SearchQuery(
                    properties.getCity(),
                    properties.getStreet(),
                    properties.getMaxBudget()
            );

            log.info("Запуск цикла мониторинга: город='{}', улица='{}', бюджет={} ₽, площадок={}",
                    query.city(), query.street(), query.maxBudget(), activeParsers.size());

            EvaluationResult total = runWithBrowser(activeParsers, query);

            log.info("Цикл мониторинга завершён: обработано={}, новых={}, изменений цены={}, уведомлений={}, пропущено={}",
                    total.processed(),
                    total.newListings(),
                    total.priceChanges(),
                    total.notificationsSent(),
                    total.skippedInvalid());
        } catch (RuntimeException e) {
            log.error("Критическая ошибка во время цикла мониторинга: {}", e.getMessage(), e);
        } finally {
            running.set(false);
        }
    }

    private EvaluationResult runWithBrowser(List<ListingParser> activeParsers, SearchQuery query) {
        final EvaluationResult[] holder = {EvaluationResult.empty()};

        browserService.runWithSession(session -> {
            for (int i = 0; i < activeParsers.size(); i++) {
                ListingParser parser = activeParsers.get(i);
                try {
                    List<ParsedListing> parsedListings = parser.parse(query, session);
                    EvaluationResult siteResult = evaluationService.evaluateAndSave(parsedListings, query);
                    holder[0] = holder[0].plus(siteResult);

                    log.info("[{}] Итог: обработано={}, новых={}, изменений цены={}, уведомлений={}",
                            parser.getSource().getDisplayName(),
                            siteResult.processed(),
                            siteResult.newListings(),
                            siteResult.priceChanges(),
                            siteResult.notificationsSent());
                } catch (RuntimeException e) {
                    log.error("[{}] Ошибка парсинга, переходим к следующей площадке: {}",
                            parser.getSource().getDisplayName(), e.getMessage());
                }

                if (i < activeParsers.size() - 1) {
                    session.pauseBetweenSites();
                }
            }
        });

        return holder[0];
    }
}
