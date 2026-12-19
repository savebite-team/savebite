# ARCHITECTURE

```
 apps/mobile (Expo) ─┐                         ┌─> PostgreSQL + PostGIS (источник истины)
                     ├─ HTTPS / JSON ─> services/api (Spring Boot, модульный монолит)
 apps/web (React) ───┘                         └─> services/intelligence (FastAPI, только чтение входных данных)
```

- `services/api` владеет всем состоянием. Пакеты по фичам: auth, organization, catalog, inventory, pricing, offers, orders, analytics, shared.
- `services/intelligence` — внутренний сервис. Получает историю продаж в запросе, возвращает прогноз с версией модели и флагом fallback. Не имеет доступа к БД.
- Клиенты используют типы, сгенерированные из `packages/contracts/openapi.yaml`, и не дублируют бизнес-логику.
- События (`order.reserved`, `order.picked_up` …) пишутся в `outbox_events` в той же транзакции. Отправка — следующий этап.

## Ключевые решения
См. `docs/adr`. Коротко:
- Атомарная бронь — условный `UPDATE offers ... WHERE reserved + sold + qty <= total`. Из двух покупателей последней единицы один получает 201, второй — 409.
- Выдача: блокировка заказа (`SELECT FOR UPDATE`) → FEFO-списание партий → перевод брони в продажу. Порядок блокировок везде одинаковый: заказ → партии → предложение.
- Распределение остатка между предложениями: сумма `(total − sold)` активных предложений ≤ непросроченный onHand. Филиал блокируется на время создания предложения.
