# DEPLOYMENT

Деплой не настроен и не выполнялся. Есть только конфигурация:
- `compose.yaml` + `compose.prod.yaml` — пилот на одном VPS (Caddy с TLS → web и api; postgres и intelligence без публичных портов).
- `.github/workflows/deploy-staging.yml` — шаблон, запуск вручную с approval.

Нужно перед первым деплоем: VPS, домен и DNS A-запись, секреты (`POSTGRES_PASSWORD`, `JWT_SECRET`, `ML_SERVICE_TOKEN`) в GitHub Environments, резервные копии БД вне сервера и проверка восстановления.
