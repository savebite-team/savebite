# Monitoring

Пока не настроено. План: Prometheus scrape `api:8080/actuator/prometheus` (только во внутренней сети), Grafana-дашборды по задержкам, ошибкам, конфликтам брони (409), очереди outbox и fallback прогнозов.
