package com.flatparser.parser;

import com.flatparser.config.ParserProperties;
import com.flatparser.model.SourceSite;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.options.Proxy;
import com.microsoft.playwright.options.WaitUntilState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Управляет жизненным циклом Playwright/Chromium на время одного цикла парсинга.
 * Браузер запускается один раз на цикл, для каждой площадки создаётся отдельный BrowserContext,
 * после завершения цикла все ресурсы гарантированно закрываются.
 */
@Service
public class PlaywrightBrowserService {

    private static final Logger log = LoggerFactory.getLogger(PlaywrightBrowserService.class);

    private static final List<String> CHROMIUM_ARGS = List.of(
            "--disable-blink-features=AutomationControlled",
            "--no-sandbox",
            "--disable-dev-shm-usage",
            "--disable-gpu"
    );

    private static final String STEALTH_INIT_SCRIPT = """
            Object.defineProperty(navigator, 'webdriver', { get: () => undefined });
            window.chrome = window.chrome || { runtime: {} };
            Object.defineProperty(navigator, 'languages', { get: () => ['ru-RU', 'ru', 'en-US', 'en'] });
            """;

    private static final List<String> ANTI_BOT_MARKERS = List.of(
            "доступ ограничен",
            "проблема с ip",
            "подтвердите, что вы не робот",
            "вы не робот",
            "captcha",
            "smartcaptcha",
            "qrator",
            "ddos-guard",
            "cf-browser-verification"
    );

    private final ParserProperties.PlaywrightProperties config;

    public PlaywrightBrowserService(ParserProperties parserProperties) {
        this.config = parserProperties.getPlaywright();
    }

    public void runWithSession(Consumer<BrowserSession> action) {
        try (Playwright playwright = Playwright.create()) {
            BrowserType.LaunchOptions launchOptions = buildLaunchOptions();
            try (Browser browser = playwright.chromium().launch(launchOptions)) {
                BrowserSession session = new BrowserSession(browser, config);
                action.accept(session);
            }
        }
    }

    private BrowserType.LaunchOptions buildLaunchOptions() {
        BrowserType.LaunchOptions options = new BrowserType.LaunchOptions()
                .setHeadless(config.isHeadless())
                .setArgs(CHROMIUM_ARGS);

        if (config.getProxyServer() != null && !config.getProxyServer().isBlank()) {
            Proxy proxy = new Proxy(config.getProxyServer().trim());
            if (config.getProxyUsername() != null && !config.getProxyUsername().isBlank()) {
                proxy.setUsername(config.getProxyUsername());
            }
            if (config.getProxyPassword() != null && !config.getProxyPassword().isBlank()) {
                proxy.setPassword(config.getProxyPassword());
            }
            options.setProxy(proxy);
            log.info("Playwright настроен с прокси: {}", config.getProxyServer());
        }
        return options;
    }

    static boolean looksLikeAntiBotPage(String title, String html) {
        String lowerTitle = title == null ? "" : title.toLowerCase(Locale.ROOT);
        for (String marker : ANTI_BOT_MARKERS) {
            if (lowerTitle.contains(marker)) {
                return true;
            }
        }
        if (html == null || html.length() > 150_000) {
            // Полноценная выдача объявлений обычно крупнее заглушки капчи
            return false;
        }
        String lowerHtml = html.toLowerCase(Locale.ROOT);
        int hits = 0;
        for (String marker : ANTI_BOT_MARKERS) {
            if (lowerHtml.contains(marker)) {
                hits++;
                if (hits >= 1 && html.length() < 40_000) {
                    return true;
                }
            }
        }
        return hits >= 2;
    }

    public static class BrowserSession {

        private final Browser browser;
        private final ParserProperties.PlaywrightProperties config;

        public BrowserSession(Browser browser, ParserProperties.PlaywrightProperties config) {
            this.browser = browser;
            this.config = config;
        }

        public String fetchRenderedHtml(SourceSite source, String url, String waitSelector) {
            int maxAttempts = Math.max(1, config.getMaxRetries());
            RuntimeException lastException = null;

            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                try {
                    return doFetch(source, url, waitSelector);
                } catch (AntiBotDetectedException e) {
                    lastException = e;
                    log.warn("[{}] Обнаружена антибот-страница (попытка {}/{}): {}",
                            source.getDisplayName(), attempt, maxAttempts, e.getMessage());
                } catch (RuntimeException e) {
                    lastException = e;
                    log.warn("[{}] Ошибка загрузки страницы {} (попытка {}/{}): {}",
                            source.getDisplayName(), url, attempt, maxAttempts, e.getMessage());
                }

                if (attempt < maxAttempts) {
                    sleepQuietly(config.getRetryDelayMs());
                }
            }

            throw lastException != null
                    ? lastException
                    : new IllegalStateException("Не удалось загрузить страницу " + url);
        }

        public void pauseBetweenSites() {
            sleepQuietly(config.getDelayBetweenSitesMs());
        }

        private String doFetch(SourceSite source, String url, String waitSelector) {
            Browser.NewContextOptions contextOptions = new Browser.NewContextOptions()
                    .setUserAgent(config.getUserAgent())
                    .setLocale(config.getLocale())
                    .setTimezoneId(config.getTimezoneId())
                    .setViewportSize(1366, 768);

            try (BrowserContext context = browser.newContext(contextOptions)) {
                context.addInitScript(STEALTH_INIT_SCRIPT);
                Page page = context.newPage();
                page.setDefaultTimeout(config.getTimeoutMs());
                page.setDefaultNavigationTimeout(config.getTimeoutMs());

                log.info("[{}] Открытие страницы: {}", source.getDisplayName(), url);
                page.navigate(url, new Page.NavigateOptions()
                        .setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
                        .setTimeout(config.getTimeoutMs()));

                if (waitSelector != null && !waitSelector.isBlank()) {
                    try {
                        page.waitForSelector(waitSelector, new Page.WaitForSelectorOptions()
                                .setTimeout(Math.min(config.getTimeoutMs(), 15_000)));
                    } catch (TimeoutError ignored) {
                        log.debug("[{}] Селектор '{}' не появился за отведённое время, проверяем текущий DOM",
                                source.getDisplayName(), waitSelector);
                    }
                }

                if (config.getNavigationWaitMs() > 0) {
                    page.waitForTimeout(config.getNavigationWaitMs());
                }

                // Небольшой скролл помогает догрузить lazy-элементы карточек
                page.evaluate("window.scrollBy(0, 800)");
                page.waitForTimeout(800);

                String title = page.title();
                String html = page.content();

                if (looksLikeAntiBotPage(title, html)) {
                    throw new AntiBotDetectedException("title='" + title + "' для URL " + url);
                }

                return html;
            }
        }

        private void sleepQuietly(int millis) {
            if (millis <= 0) {
                return;
            }
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
