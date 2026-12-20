# flat_parser

Сервис на **Java 17 + Spring Boot 3.3 + Maven** для периодического мониторинга объявлений о продаже квартир по заданной улице и городу на площадках **Avito**, **ЦИАН** и **ДомКлик** с использованием **Playwright** (рендеринг JS) и **MongoDB** (NoSQL).

## Как работает

1. При запуске (если `run-on-startup: true`) и далее **каждые 30 минут** (`0 */30 * * * *`) планировщик запускает цикл мониторинга.
2. Открывается один экземпляр Chromium через Playwright; для каждой площадки создаётся отдельный `BrowserContext` с русской локалью, таймзоной и задержками между запросами.
3. Из каждого сайта извлекаются квартиры по заданному городу и улице, цены нормализуются в `BigDecimal` (поддерживаются `₽`, неразрывные пробелы, `млн`, `тыс`).
4. Ошибка или антибот-страница на одной площадке не останавливают обход остальных.
5. Объявления сохраняются в коллекцию MongoDB `listings` (уникальный индекс по `(source, externalId)`) с историей изменения цен (`priceHistory`).
6. Уведомление отправляется (сейчас через заглушку `StubNotificationService`, которая пишет форматированное сообщение в лог):
   - для **нового** объявления, если `price <= maxBudget`;
   - при **снижении цены** существующего объявления, если `price <= maxBudget` и цена ниже `lastNotifiedPrice` (защита от спама при колебании цены).

## Структура проекта

```text
src/main/java/com/flatparser/
├── FlatParserApplication.java           # Точка входа (@EnableScheduling)
├── config/
│   ├── AppConfig.java                   # Бин Clock
│   └── ParserProperties.java            # Типизированная конфигурация app.parser.*
├── model/                               # Document-сущность Listing, PricePoint, enum и record DTO
├── repository/
│   └── ListingRepository.java           # Spring Data MongoDB репозиторий
├── parser/
│   ├── ListingParser.java               # Общий интерфейс парсеров
│   ├── PlaywrightBrowserService.java    # Жизненный цикл Playwright/Chromium, ретраи, прокси, детекция антибота
│   ├── PriceParser.java                 # Парсинг цен, площади и комнатности
│   ├── TextMatchingUtils.java           # Нормализация и проверка соответствия улице
│   ├── AvitoParser.java                 # Парсер Avito
│   ├── CianParser.java                  # Парсер ЦИАН
│   └── DomClickParser.java              # Парсер ДомКлик (DOM + JSON-LD fallback)
├── notification/
│   ├── NotificationService.java         # Интерфейс отправки уведомлений
│   └── StubNotificationService.java     # Заглушка (вывод в лог)
├── service/
│   ├── ListingEvaluationService.java    # Сохранение в MongoDB, история цен, логика уведомлений
│   ├── FlatMonitoringService.java       # Оркестрация площадок и защита от параллельного запуска
│   └── EvaluationResult.java            # Статистика прохода
└── scheduler/
    └── FlatParserScheduler.java         # Запуск на старте и по cron каждые 30 минут
```

## Быстрый старт (Docker Compose)

1. Скопируйте файл окружения и укажите свой город, улицу и бюджет:
   ```bash
   cp .env.example .env
   ```
2. Запустите MongoDB и приложение:
   ```bash
   docker compose up --build
   ```

## Локальный запуск (Maven)

Требуются: **JDK 17**, **Maven 3.9+**, **MongoDB 6/7**.

1. Поднимите MongoDB (например, только базу через Docker):
   ```bash
   docker compose up -d mongodb
   ```
2. Установите браузер Chromium для Playwright:
   ```bash
   mvn exec:java -e -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
   ```
   На Linux также может понадобиться установка системных библиотек:
   ```bash
   mvn exec:java -e -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install-deps chromium"
   ```
3. Запустите юнит-тесты:
   ```bash
   mvn test
   ```
4. Запустите приложение (параметры можно переопределять через переменные окружения или `src/main/resources/application.yml`):
   ```bash
   PARSER_CITY="Москва" PARSER_STREET="Арбат" PARSER_MAX_BUDGET=15000000 mvn spring-boot:run
   ```

## Конфигурация

Основные параметры в `src/main/resources/application.yml`:

| Переменная окружения | Описание | По умолчанию |
|---|---|---|
| `MONGODB_URI` | Строка подключения к MongoDB | `mongodb://localhost:27017/flat_parser` |
| `PARSER_CITY` | Город поиска | `Москва` |
| `PARSER_STREET` | Улица поиска | `Арбат` |
| `PARSER_MAX_BUDGET` | Максимальный бюджет в рублях | `15000000` |
| `PARSER_CRON` | Cron-выражение расписания | `0 */30 * * * *` |
| `PARSER_RUN_ON_STARTUP` | Выполнять ли первый проход сразу при старте | `true` |
| `AVITO_CITY_SLUG` | Слаг города в URL Avito | `moskva` |
| `AVITO_SEARCH_URL` | Прямой URL поиска Avito (переопределяет `city-slug`/`street`) | пусто |
| `CIAN_REGION_ID` | ID региона ЦИАН (`1` — Москва, `2` — СПб) | `1` |
| `CIAN_SEARCH_URL` | Прямой URL поиска ЦИАН | пусто |
| `DOMCLICK_CITY_SLUG` | Слаг города ДомКлик | `msk` |
| `DOMCLICK_SEARCH_URL` | Прямой URL поиска ДомКлик | пусто |
| `PLAYWRIGHT_PROXY_SERVER` | Опциональный прокси (`http://host:port` / `socks5://...`) | пусто |
| `PLAYWRIGHT_PROXY_USERNAME` | Логин прокси | пусто |
| `PLAYWRIGHT_PROXY_PASSWORD` | Пароль прокси | пусто |

> **Совет для точной фильтрации:** на Avito, ЦИАН и ДомКлик поиск по улице часто точнее работает с внутренними ID географии в URL. Можно один раз выбрать город и улицу в обычном браузере и вставить готовую ссылку в `AVITO_SEARCH_URL`, `CIAN_SEARCH_URL` и `DOMCLICK_SEARCH_URL`.

## Антибот и стабильность

Площадки Avito, ЦИАН и ДомКлик используют защиту от автоматического доступа (капчи, Qrator, проверка IP, периодическая смена вёрстки):
- В `PlaywrightBrowserService` настроены реалистичный User-Agent, русская локаль, таймзона, скрытие `navigator.webdriver`, плавный скролл, ретраи и паузы между площадками.
- При необходимости укажите резидентский/мобильный прокси через `PLAYWRIGHT_PROXY_*`.
- Селекторы площадок вынесены в отдельные классы (`AvitoParser`, `CianParser`, `DomClickParser`) с методами `parseHtml(...)`, которые покрыты тестами и легко обновляются при смене вёрстки.

## Подключение реальных уведомлений (Telegram / Email / Webhook)

Реализуйте интерфейс `com.flatparser.notification.NotificationService` и пометьте новый бин аннотацией `@Primary` (или замените `StubNotificationService`). В `NotificationEvent` уже передаются `listing`, `reason` (`NEW_LISTING` / `PRICE_DROP`), `previousPrice` и `budget`.
