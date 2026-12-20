package com.flatparser.notification;

import com.flatparser.model.Listing;
import com.flatparser.model.NotificationEvent;
import com.flatparser.model.NotificationReason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Заглушка отправки уведомлений.
 * Для подключения Telegram / Email / Webhook достаточно реализовать {@link NotificationService}
 * и пометить новую реализацию как @Primary (или переключить через @ConditionalOnProperty).
 */
@Service
public class StubNotificationService implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(StubNotificationService.class);
    private static final Locale RU_LOCALE = new Locale("ru", "RU");

    @Override
    public void notify(NotificationEvent event) {
        Listing listing = event.listing();
        BigDecimal savings = event.budget().subtract(listing.getPrice());

        StringBuilder message = new StringBuilder();
        message.append("\n================ [УВЕДОМЛЕНИЕ - ЗАГЛУШКА] ================\n");
        message.append("Причина:  ").append(event.reason().getDescription()).append('\n');
        message.append("Площадка: ").append(listing.getSource().getDisplayName()).append('\n');
        message.append("Заголовок:").append(' ').append(listing.getTitle()).append('\n');
        message.append("Адрес:    ").append(listing.getAddress()).append('\n');
        message.append("Цена:     ").append(formatRub(listing.getPrice()));
        if (event.reason() == NotificationReason.PRICE_DROP && event.previousPrice() != null) {
            BigDecimal drop = event.previousPrice().subtract(listing.getPrice());
            message.append(" (было ").append(formatRub(event.previousPrice()))
                    .append(", снижение на ").append(formatRub(drop)).append(')');
        }
        message.append('\n');
        message.append("Бюджет:   ").append(formatRub(event.budget()))
                .append(" (запас: ").append(formatRub(savings)).append(")\n");
        if (listing.getRooms() != null || listing.getAreaSqm() != null) {
            message.append("Детали:   ");
            if (listing.getRooms() != null) {
                message.append(listing.getRooms()).append("-комн.");
            }
            if (listing.getAreaSqm() != null) {
                if (listing.getRooms() != null) {
                    message.append(", ");
                }
                message.append(String.format(RU_LOCALE, "%.1f м²", listing.getAreaSqm()));
            }
            message.append('\n');
        }
        message.append("Ссылка:   ").append(listing.getUrl()).append('\n');
        message.append("==========================================================");

        log.info("{}", message);
    }

    private String formatRub(BigDecimal amount) {
        NumberFormat format = NumberFormat.getIntegerInstance(RU_LOCALE);
        return format.format(amount) + " ₽";
    }
}
