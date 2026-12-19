# SaveBite

B2B2C-платформа для кофеен, пекарен и локального ритейла: учёт партий и остатков, скидки на остатки дня, бронирование и самовывоз по QR-коду.

Это учебный командный проект. Реализован базовый вертикальный срез (P0), а не весь план: что именно сделано, смотри в `docs/PROJECT_STATUS.md`.

## Структура

| Папка | Что внутри | Стек |
|---|---|---|
| `services/api` | Core API, единственный источник истины | Java 21, Spring Boot 3, PostgreSQL, Flyway |
| `services/intelligence` | Прогноз спроса (baseline), внутренний сервис | Python 3.12+, FastAPI, uv |
| `apps/web` | Кабинет бизнеса и экран персонала | React, TypeScript, Vite, TanStack Query |
| `apps/mobile` | Приложение покупателя | Expo, React Native, Expo Router |
| `packages/contracts` | Канонический OpenAPI | OpenAPI 3.1 |
| `packages/api-client` | TS-типы, сгенерированные из OpenAPI | openapi-typescript |
| `packages/design-tokens` | Цвета, отступы, шрифты → CSS и TS | Node script |
| `packages/i18n` | Переводы RU / KY / EN | JSON |
| `analytics/sql` | Определения метрик в SQL | PostgreSQL |
| `infrastructure` | Docker, Caddy, скрипты | Docker Compose |
| `docs` | Спецификация, архитектура, ADR | Markdown |

## Что нужно установить

Git, Docker Desktop, JDK 21, Gradle 8.14+ (или IntelliJ IDEA), Node 22 + pnpm 10, Python 3.12+ и uv.

## Быстрый старт

```bash
cp .env.example .env
make setup        # pnpm install + uv sync
make dev          # поднимает postgres, api, intelligence, web в Docker
```

Windows (PowerShell):

```powershell
Copy-Item .env.example .env
./infrastructure/scripts/dev.ps1 setup
./infrastructure/scripts/dev.ps1 dev
```

После запуска:

- Web: http://localhost:5173
- API: http://localhost:8080/actuator/health
- Intelligence: http://localhost:8000/health

## Команды

| Make | PowerShell | Что делает |
|---|---|---|
| `make setup` | `dev.ps1 setup` | ставит зависимости |
| `make dev` | `dev.ps1 dev` | запускает всё в Docker |
| `make test` | `dev.ps1 test` | тесты всех модулей |
| `make lint` | `dev.ps1 lint` | линтеры |
| `make build` | `dev.ps1 build` | сборка |
| `make down` | `dev.ps1 down` | остановить контейнеры |

## Разработка по частям

- Backend без фронта: `cd services/api && gradle bootRun` (нужен запущенный postgres: `docker compose up -d postgres`).
- Web без backend: `pnpm --filter @savebite/web dev:mock`. Ответы API берутся из MSW-моков.
- ML отдельно: `cd services/intelligence && uv run savebite-ml serve`.

Правила работы в команде описаны в `CONTRIBUTING.md`, а распределение частей — в `docs/TEAM_SPLIT.md`.

## Главный сценарий (P0)

Владелец регистрируется и создаёт организацию, филиал и товар → принимает партию → создаёт скидочное предложение → покупатель бронирует → сотрудник вводит код выдачи → физический остаток уменьшается один раз → записывается продажа.
