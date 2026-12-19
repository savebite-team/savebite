# PROJECT_STATUS

Дата: 2026-12-15. Версия: 0.1.0 (базовый P0).

## Что реализовано

| Часть | Статус | Что есть |
|---|---|---|
| Монорепо, docs, ADR | готово | структура, README, ADR 0001–0008, CODEOWNERS, шаблоны PR/issue |
| Контракт OpenAPI | готово | 24 операции, Problem Details, ML-контракт; TS-клиент сгенерирован, drift-check |
| Backend (services/api) | реализовано, не собрано локально | auth (JWT), организации/филиалы/сотрудники, товары, партии, остатки, предпросмотр цены, предложения, атомарная бронь с Idempotency-Key, отмена, «готов», выдача по коду с FEFO, истечение броней, сводка |
| Web (apps/web) | готово | вход/регистрация, выбор организации и филиала, сводка, товары, остатки, предложения с предпросмотром цены, заказы, экран выдачи |
| Mobile (apps/mobile) | JS-бандл собирается | лента рядом (геолокация опционально), карточка и бронь, мои заказы с QR и кодом, вход/регистрация |
| ML (services/intelligence) | готово (baseline) | seasonal naive / rolling mean / category default, исключение stockout, walk-forward backtest, FastAPI `/v1/forecast` |
| Аналитика | готово (SQL) | views продаж, sell-through, no-show; golden-тест |
| Design tokens, i18n | готово | токены → CSS/JS, проверка контраста WCAG AA, RU/KY/EN |
| CI | написан, на GitHub ещё не запускался | path-фильтры, агрегирующий `ci-status`, gitleaks, dependabot |
| Деплой | не выполнялся | compose.prod.yaml и Caddy — только конфигурация |

## Реально выполненные проверки

| Проверка | Результат |
|---|---|
| `redocly lint` обоих контрактов | без ошибок |
| `pnpm check:drift` | клиент совпадает с контрактом |
| design-tokens `node --test` | 7/7 |
| i18n `vitest` | 6/6 |
| api-client `vitest` + `tsc` | 2/2 |
| web `tsc`, `eslint`, `vitest` | 7/7 |
| web `vite build` (моки в бандл не попали) | собрано |
| mobile `tsc`, `vitest` | 8/8 |
| mobile `expo export --platform android` | бандл 3.76 MB собран |
| intelligence `ruff`, `mypy --strict`, `pytest` | 17/17, покрытие 76% |
| `savebite-ml backtest` на синтетике | MAE 0.77–3.21, WAPE 0.11–0.26 (только синтетика!) |
| Миграция V1 на PostgreSQL 16 | применена (без PostGIS-колонки: PostGIS не был установлен) |
| Golden-тест аналитики | пройден |
| Гонка 10 параллельных броней последней единицы (SQL из OfferRepository) | успешна ровно 1 |
| CHECK/UNIQUE: оверселл, отрицательный остаток, повторное списание выдачи | БД отклоняет |
| dev-seed дважды подряд | идемпотентен |
| `PricingCalculator`, `OrderStatus` (javac + проверки) | пройдены |
| `docker compose config` dev и prod | валидны; в prod наружу только 80/443 |

## Не проверено (честно)

- **Сборка Spring Boot и JUnit/Testcontainers** — в среде сборки Maven Central был недоступен. Код написан и вычитан, но первый `gradle test` выполнит CI или вы локально. Если что-то не скомпилируется — это первое, что нужно починить.
- **Docker-образы** — не было Docker daemon.
- **Mobile на устройстве** — только JS-бандл; на эмуляторе/телефоне не запускалось. iOS не проверялся.
- **E2E (Playwright, Maestro), k6, ZAP** — не написаны.

## Известные ограничения P0

- Нет refresh-токенов: web теряет вход при перезагрузке, mobile — через 30 минут.
- Нет rate limit на вход и ручной ввод кода выдачи.
- Нет камеры-сканера QR (только ручной ввод), карты, push, CSV-импорта, списаний, правил цен с расписанием.
- ML не подключён к API (контракт и сервис готовы, клиент в Java — следующий шаг).
- `gradlew` не в репозитории — см. `docs/runbooks/LOCAL_DEVELOPMENT.md`.

## Следующие шаги

1. Запустить CI, починить backend по результатам `gradle test`.
2. Добавить Gradle wrapper.
3. Refresh-токены + rate limit.
4. Playwright: владелец → предложение → бронь через API → выдача.
5. Камера-сканер и карта в mobile.
