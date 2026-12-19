# SECURITY

- Пароли: BCrypt. Логи не содержат паролей, токенов и кодов выдачи.
- Access token: JWT HS256, 30 минут, в заголовке Authorization. Web держит его в памяти (не в localStorage), mobile — в SecureStore.
- CSRF: не нужен, пока cookie не используются. При добавлении refresh-cookie включить CSRF для `/auth/refresh`.
- CORS: точный список origin из `SAVEBITE_CORS_ORIGINS`.
- Tenant isolation: `AccessGuard` проверяет членство и роль по данным БД для каждого ресурса. Есть интеграционный тест на 403 для чужой организации.
- Код выдачи: HMAC от id заказа с серверным секретом. В БД только SHA-256 от кода. Код не содержит PII.
- Ошибки: Problem Details без stack trace, с correlationId.
- Известные пробелы: нет rate limit на login и ручной ввод кода, нет refresh/revoke, нет аудита действий. Всё это в ROADMAP.
