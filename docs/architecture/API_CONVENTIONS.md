# API_CONVENTIONS

- Префикс `/api/v1`. JSON, camelCase. UUID в путях.
- Деньги — `*Minor` (целые тыйыны). Время — ISO-8601 UTC. Даты отчёта — `YYYY-MM-DD` по Бишкеку.
- Ошибки — `application/problem+json`: `type`, `title`, `status`, `detail`, `code`, `correlationId`, `fieldErrors[]`.
- Коды: 400 некорректный запрос, 401 нет токена, 403 нет доступа, 404 не найдено, 409 конфликт состояния, 422 бизнес-валидация.
- Пагинация: `page` (с 0), `size` (≤100). Ответ: `items`, `page`, `size`, `totalElements`.
- Бронь требует `Idempotency-Key`. Тот же ключ и то же тело — тот же заказ. Тот же ключ и другое тело — 409 IDEMPOTENCY_KEY_REUSED.
- Любое изменение контракта: правка `openapi.yaml` → `pnpm gen:client` → обновить моки `tests/fixtures` → PR. CI проверяет drift.
