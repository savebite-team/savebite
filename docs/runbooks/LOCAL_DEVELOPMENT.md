# LOCAL_DEVELOPMENT

## Установка (Windows)
1. Git, Docker Desktop, Node 22 (`corepack enable` → pnpm), JDK 21 (Temurin), Python 3.12 + uv, IntelliJ IDEA (для Java), Android Studio (для эмулятора).
2. `git clone ...` → `Copy-Item .env.example .env` → заполнить пароли.
3. `./infrastructure/scripts/dev.ps1 setup`

## Запуск по частям
| Что | Команда |
|---|---|
| База | `docker compose up -d postgres` |
| Демо-данные | `./infrastructure/scripts/dev.ps1 seed` (логины `owner@demo.kg`, `staff@demo.kg`, `buyer@demo.kg`, пароль `demo12345`) |
| Backend | IntelliJ: открыть `services/api` как Gradle-проект → запустить `SaveBiteApplication`. Или `gradle bootRun` |
| Web на моках | `pnpm --filter @savebite/web dev:mock` |
| Web с API | `pnpm --filter @savebite/web dev` |
| Mobile | `pnpm --filter @savebite/mobile start` → `a` для Android-эмулятора. API для эмулятора: `http://10.0.2.2:8080` |
| ML | `cd services/intelligence; uv run savebite-ml serve` |

## Gradle wrapper
В репозитории нет `gradlew` (его jar не удалось сгенерировать в среде, где собирался проект). Один раз выполните в `services/api`: `gradle wrapper --gradle-version 8.14` и закоммитьте `gradlew`, `gradlew.bat`, `gradle/wrapper/*`. IntelliJ работает и без wrapper.

## Частые проблемы
- `POSTGRES_PASSWORD must be set` — не создан `.env`.
- Mobile не видит API — на реальном телефоне укажите IP компьютера в `EXPO_PUBLIC_API_URL`.
- 401 после перезагрузки web — так задумано в P0: токен хранится только в памяти.
