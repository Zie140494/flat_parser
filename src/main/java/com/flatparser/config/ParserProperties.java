package com.flatparser.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

@Validated
@ConfigurationProperties(prefix = "app.parser")
public class ParserProperties {

    private boolean enabled = true;
    private boolean runOnStartup = true;

    @NotBlank
    private String cron = "0 */30 * * * *";

    @NotBlank
    private String city;

    @NotBlank
    private String street;

    @NotNull
    @DecimalMin(value = "1", message = "maxBudget must be positive")
    private BigDecimal maxBudget;

    @Valid
    @NotNull
    private Sources sources = new Sources();

    @Valid
    @NotNull
    private PlaywrightProperties playwright = new PlaywrightProperties();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isRunOnStartup() {
        return runOnStartup;
    }

    public void setRunOnStartup(boolean runOnStartup) {
        this.runOnStartup = runOnStartup;
    }

    public String getCron() {
        return cron;
    }

    public void setCron(String cron) {
        this.cron = cron;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getStreet() {
        return street;
    }

    public void setStreet(String street) {
        this.street = street;
    }

    public BigDecimal getMaxBudget() {
        return maxBudget;
    }

    public void setMaxBudget(BigDecimal maxBudget) {
        this.maxBudget = maxBudget;
    }

    public Sources getSources() {
        return sources;
    }

    public void setSources(Sources sources) {
        this.sources = sources;
    }

    public PlaywrightProperties getPlaywright() {
        return playwright;
    }

    public void setPlaywright(PlaywrightProperties playwright) {
        this.playwright = playwright;
    }

    public static class Sources {
        @Valid
        @NotNull
        private AvitoProperties avito = new AvitoProperties();

        @Valid
        @NotNull
        private CianProperties cian = new CianProperties();

        @Valid
        @NotNull
        private DomClickProperties domclick = new DomClickProperties();

        public AvitoProperties getAvito() {
            return avito;
        }

        public void setAvito(AvitoProperties avito) {
            this.avito = avito;
        }

        public CianProperties getCian() {
            return cian;
        }

        public void setCian(CianProperties cian) {
            this.cian = cian;
        }

        public DomClickProperties getDomclick() {
            return domclick;
        }

        public void setDomclick(DomClickProperties domclick) {
            this.domclick = domclick;
        }
    }

    public static class AvitoProperties {
        private boolean enabled = true;

        @NotBlank
        private String baseUrl = "https://www.avito.ru";

        @NotBlank
        private String citySlug = "moskva";

        private String searchUrl = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getCitySlug() {
            return citySlug;
        }

        public void setCitySlug(String citySlug) {
            this.citySlug = citySlug;
        }

        public String getSearchUrl() {
            return searchUrl;
        }

        public void setSearchUrl(String searchUrl) {
            this.searchUrl = searchUrl;
        }
    }

    public static class CianProperties {
        private boolean enabled = true;

        @NotBlank
        private String baseUrl = "https://www.cian.ru";

        @Min(1)
        private int regionId = 1;

        private String searchUrl = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public int getRegionId() {
            return regionId;
        }

        public void setRegionId(int regionId) {
            this.regionId = regionId;
        }

        public String getSearchUrl() {
            return searchUrl;
        }

        public void setSearchUrl(String searchUrl) {
            this.searchUrl = searchUrl;
        }
    }

    public static class DomClickProperties {
        private boolean enabled = true;

        @NotBlank
        private String baseUrl = "https://domclick.ru";

        @NotBlank
        private String citySlug = "msk";

        private String searchUrl = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getCitySlug() {
            return citySlug;
        }

        public void setCitySlug(String citySlug) {
            this.citySlug = citySlug;
        }

        public String getSearchUrl() {
            return searchUrl;
        }

        public void setSearchUrl(String searchUrl) {
            this.searchUrl = searchUrl;
        }
    }

    public static class PlaywrightProperties {
        private boolean headless = true;

        @Min(1000)
        private int timeoutMs = 45000;

        @Min(0)
        private int navigationWaitMs = 3500;

        @Min(0)
        private int delayBetweenSitesMs = 2500;

        @Min(1)
        private int maxRetries = 2;

        @Min(0)
        private int retryDelayMs = 3000;

        @NotBlank
        private String userAgent =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

        @NotBlank
        private String locale = "ru-RU";

        @NotBlank
        private String timezoneId = "Europe/Moscow";

        private String proxyServer = "";
        private String proxyUsername = "";
        private String proxyPassword = "";

        public boolean isHeadless() {
            return headless;
        }

        public void setHeadless(boolean headless) {
            this.headless = headless;
        }

        public int getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(int timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        public int getNavigationWaitMs() {
            return navigationWaitMs;
        }

        public void setNavigationWaitMs(int navigationWaitMs) {
            this.navigationWaitMs = navigationWaitMs;
        }

        public int getDelayBetweenSitesMs() {
            return delayBetweenSitesMs;
        }

        public void setDelayBetweenSitesMs(int delayBetweenSitesMs) {
            this.delayBetweenSitesMs = delayBetweenSitesMs;
        }

        public int getMaxRetries() {
            return maxRetries;
        }

        public void setMaxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
        }

        public int getRetryDelayMs() {
            return retryDelayMs;
        }

        public void setRetryDelayMs(int retryDelayMs) {
            this.retryDelayMs = retryDelayMs;
        }

        public String getUserAgent() {
            return userAgent;
        }

        public void setUserAgent(String userAgent) {
            this.userAgent = userAgent;
        }

        public String getLocale() {
            return locale;
        }

        public void setLocale(String locale) {
            this.locale = locale;
        }

        public String getTimezoneId() {
            return timezoneId;
        }

        public void setTimezoneId(String timezoneId) {
            this.timezoneId = timezoneId;
        }

        public String getProxyServer() {
            return proxyServer;
        }

        public void setProxyServer(String proxyServer) {
            this.proxyServer = proxyServer;
        }

        public String getProxyUsername() {
            return proxyUsername;
        }

        public void setProxyUsername(String proxyUsername) {
            this.proxyUsername = proxyUsername;
        }

        public String getProxyPassword() {
            return proxyPassword;
        }

        public void setProxyPassword(String proxyPassword) {
            this.proxyPassword = proxyPassword;
        }
    }
}
