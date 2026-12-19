# DATA_MODEL

Источник: `services/api/src/main/resources/db/migration/V1__init.sql`.

| Таблица | Назначение | Важные ограничения |
|---|---|---|
| users | аккаунты | уникальный email (без учёта регистра) |
| organizations, memberships | тенант и роли в нём | (user, org) уникально |
| locations | филиалы, координаты, часовой пояс | PostGIS `geo` + GiST-индекс |
| products | каталог | floor ≤ base, SKU уникален в организации |
| inventory_batches | партии | on_hand ≥ 0, on_hand ≤ received |
| stock_movements | неизменяемая история движений | одна PICKUP-запись на (заказ, партия) |
| offers | предложения | reserved + sold ≤ total, price ≤ base |
| orders | брони/заказы | снимок цены, хэш кода выдачи, уникален в филиале |
| idempotency_keys | повтор запросов брони | PK (user, key) |
| sales | фактические продажи | одна продажа на заказ |
| outbox_events | транзакционный outbox | |
| audit_log | аудит | |

Не реализованы в P0 (есть в плане): business_hours, calendar_exceptions, supply_plans, waste_records, pricing_rules/decisions, pickup_tokens (код считается через HMAC), payments, forecasts, favorites, device_tokens, notifications, reviews, subscriptions.

## Остатки
- **onHand** — сумма on_hand непросроченных партий.
- **allocated** — выделено в активные предложения (total − sold).
- **reserved** — забронировано, но не выдано.
- **available** — onHand − allocated, можно выделить в новое предложение.

## Машина состояний заказа
RESERVED → CONFIRMED → READY → PICKED_UP. CANCELLED — из RESERVED/CONFIRMED/READY. EXPIRED — из RESERVED/CONFIRMED по таймеру. NO_SHOW — из READY по таймеру. Финальные состояния не меняются.

## Машина состояний предложения
ACTIVE ⇄ SOLD_OUT (по броням), ACTIVE/SOLD_OUT → PAUSED, любое открытое → EXPIRED после конца окна. DRAFT/SCHEDULED/CANCELLED есть в enum, но в P0 не используются.
