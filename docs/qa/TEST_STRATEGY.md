# TEST_STRATEGY

| Уровень | Что | Где |
|---|---|---|
| Unit | цены и округление, машина состояний заказа, коды выдачи | services/api/src/test (JUnit) |
| Integration | P0-сценарий, гонка за последнюю единицу, повторная выдача, idempotency, tenant isolation, отмена | `P0FlowIT` (Testcontainers + PostGIS) |
| Unit | токены и контраст, форматирование денег/времени, ключи переводов | packages/* (node:test, vitest) |
| Component | вход, выдача по коду (успех/409/404) на MSW | apps/web/test |
| Unit | idempotency-ключ брони, фильтр ленты | apps/mobile/test |
| Unit/API | baseline-прогноз, утечка будущего, stockout, метрики, валидация FastAPI | services/intelligence/tests |
| SQL golden | метрики, границы дня по Бишкеку, чужая организация | analytics/sql/tests |

Правила: не мокать критическую бизнес-логику, не отключать упавшие тесты, тесты с БД — только на PostgreSQL (не H2). Без Docker интеграционный тест пропускается, а не «проходит».

Нет пока: Playwright E2E против живого API, Maestro для mobile, k6, ZAP.
