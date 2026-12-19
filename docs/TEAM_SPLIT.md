# TEAM_SPLIT — кто что заливает

Проект разбит на 6 частей. Каждую часть заливает её владелец со своего GitHub-аккаунта. Тогда история коммитов и вкладка Contributors отражают реальное участие.

Если вас меньше пяти, объедините роли (например, design + ML у одного человека).

| Часть | Архив | Владелец | Папки |
|---|---|---|---|
| 1. Foundation | `part-1-foundation.zip` | Эрбол (lead) | корень, `.github/`, `docs/` (кроме design и analytics), `infrastructure/`, `packages/contracts`, `packages/api-client`, `tests/` |
| 2. Backend | `part-2-backend.zip` | Эрбол | `services/api/` |
| 3. Design system | `part-3-design.zip` | Участник 5 | `packages/design-tokens/`, `packages/i18n/`, `docs/design/` |
| 4. Web | `part-4-web.zip` | Участник 2 | `apps/web/` |
| 5. Mobile | `part-5-mobile.zip` | Участник 3 | `apps/mobile/` |
| 6. ML + аналитика | `part-6-ml-analytics.zip` | Участник 4 | `services/intelligence/`, `analytics/`, `docs/analytics/` |

## Порядок

1 → 2 → 3 → (4, 5, 6 в любом порядке).

Web и mobile зависят от design-tokens и i18n, поэтому часть 3 идёт раньше них. Пока не залиты все части, CI будет частично красным: это нормально. Защиту ветки main (Require PR + `ci-status`) включите после того, как зальёте всё.

## Один раз каждому участнику

```bash
git config --global user.name "Имя Фамилия"
git config --global user.email "почта-от-github@example.com"   # именно та, что в GitHub
git clone https://github.com/<org>/savebite.git
cd savebite
```

## Как заливать свою часть

Распакуйте свой архив в корень репозитория: пути внутри архива уже правильные. Дальше сделайте коммиты по шагам ниже. Изменения можно залить через PR из своей ветки или, пока защита не включена, сразу в main.

```bash
git checkout -b feat/<ваша-часть>
# распаковали архив → коммиты по шагам ниже
git push -u origin feat/<ваша-часть>
# на GitHub: Compare & pull request → Merge
```

### Часть 1 — Foundation (Эрбол)

```bash
git add README.md AGENTS.md CONTRIBUTING.md Makefile compose.yaml compose.prod.yaml .env.example .gitignore .editorconfig .gitattributes .dockerignore .npmrc package.json pnpm-workspace.yaml pnpm-lock.yaml infrastructure
git commit -m "chore: monorepo skeleton, compose and dev scripts"

git add docs
git commit -m "docs: product spec, architecture, ADRs, project status"

git add packages/contracts packages/api-client tests
git commit -m "feat(contracts): OpenAPI v1, generated TS client and fixtures"

git add .github
git commit -m "ci: GitHub Actions with path filters and aggregate status"
```

### Часть 2 — Backend (Эрбол)

```bash
cd services/api
git add build.gradle.kts settings.gradle.kts Dockerfile src/main/resources src/main/java/kg/savebite/api/SaveBiteApplication.java src/main/java/kg/savebite/api/shared src/main/java/kg/savebite/api/auth src/main/java/kg/savebite/api/organization
git commit -m "feat(api): schema, JWT auth, organizations and access guard"

git add src/main/java/kg/savebite/api/catalog src/main/java/kg/savebite/api/inventory src/main/java/kg/savebite/api/pricing
git commit -m "feat(api): catalog, inventory batches with FEFO, pricing calculator"

git add src/main/java/kg/savebite/api/offers src/main/java/kg/savebite/api/orders src/main/java/kg/savebite/api/analytics
git commit -m "feat(api): offers, atomic reservation, pickup by code, analytics summary"

git add src/test
git commit -m "test(api): pricing, order states, pickup codes, P0 integration test"
```

### Часть 3 — Design system (Участник 5)

```bash
git add packages/design-tokens
git commit -m "feat(design): design tokens with WCAG contrast checks"

git add packages/i18n
git commit -m "feat(i18n): RU/KY/EN translations and KGS/time formatters"

git add docs/design
git commit -m "docs(design): design system and screen inventory"
```

### Часть 4 — Web (Участник 2)

```bash
cd apps/web
git add package.json tsconfig.json vite.config.ts eslint.config.js index.html .env.mock Dockerfile Caddyfile public src/main.tsx src/app src/shared src/styles.css
git commit -m "feat(web): Vite app shell, routing, API client and styles"

git add src/features src/layouts src/pages
git commit -m "feat(web): business pages and staff pickup screen"

git add src/mocks test
git commit -m "test(web): MSW mocks, auth and scanner tests"
```

### Часть 5 — Mobile (Участник 3)

```bash
cd apps/mobile
git add package.json app.json eas.json tsconfig.json metro.config.js vitest.config.ts src
git commit -m "feat(mobile): Expo setup, auth storage, API client"

git add app
git commit -m "feat(mobile): offers feed, reservation and orders with QR"

git add test
git commit -m "test(mobile): idempotent reservation and feed filtering"
```

### Часть 6 — ML + аналитика (Участник 4)

```bash
cd services/intelligence
git add pyproject.toml uv.lock .dockerignore Dockerfile src/savebite_ml/__init__.py src/savebite_ml/forecast.py src/savebite_ml/metrics.py src/savebite_ml/synthetic.py
git commit -m "feat(ml): baseline forecasts, metrics, synthetic data"

git add src/savebite_ml/api.py src/savebite_ml/cli.py src/savebite_ml/backtest.py
git commit -m "feat(ml): FastAPI forecast endpoint, CLI and backtest"

git add tests
git commit -m "test(ml): leakage, stockout, metrics and API tests"

cd ../..
git add analytics docs/analytics
git commit -m "feat(analytics): metric views, catalog and golden SQL test"
```

## После заливки

1. Settings → Branches → защита `main`: Require PR, 1 approval, required check `ci-status`.
2. В `.github/CODEOWNERS` замените `@OWNER_*` на реальные ники.
3. Каждый пусть прочитает свою часть и запустит её тесты. На защите спросят именно про неё.
