# ADR 0007: API-first контракт

Статус: принято. `packages/contracts/openapi.yaml` — источник правды. TS-типы генерируются (`openapi-typescript`), CI проверяет drift. Web разрабатывается на MSW-моках из `tests/fixtures`, не дожидаясь backend.
