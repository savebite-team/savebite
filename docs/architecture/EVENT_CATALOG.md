# EVENT_CATALOG

Пишутся в `outbox_events` в той же транзакции, что и изменение. Доставка (push, аналитика) — следующий этап.

| event_type | Когда | payload |
|---|---|---|
| offer.published | создано предложение | offerId, locationId |
| order.reserved | бронь создана | orderId, offerId, quantity |
| order.ready | сотрудник отметил готовность | orderId |
| order.cancelled | отмена | orderId |
| order.expired | бронь истекла / неявка | orderId |
| order.picked_up | выдача | orderId |
