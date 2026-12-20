package com.flatparser.scheduler;

import com.flatparser.config.ParserProperties;
import com.flatparser.service.FlatMonitoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class FlatParserScheduler {

    private static final Logger log = LoggerFactory.getLogger(FlatParserScheduler.class);

    private final ParserProperties properties;
    private final FlatMonitoringService monitoringService;

    public FlatParserScheduler(ParserProperties properties, FlatMonitoringService monitoringService) {
        this.properties = properties;
        this.monitoringService = monitoringService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (properties.isEnabled() && properties.isRunOnStartup()) {
            log.info("Первый запуск мониторинга при старте приложения");
            monitoringService.runMonitoringCycle();
        }
    }

    @Scheduled(cron = "${app.parser.cron:0 */30 * * * *}")
    public void scheduledCheck() {
        monitoringService.runMonitoringCycle();
    }
}
