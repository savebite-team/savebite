.PHONY: setup dev test lint build seed down gen

setup:
	pnpm install --frozen-lockfile || pnpm install
	cd services/intelligence && uv sync

gen:
	pnpm gen:client
	pnpm --filter @savebite/design-tokens build

dev:
	docker compose --profile app up --build -d
	@echo "Web: http://localhost:5173  API: http://localhost:8080  ML: http://localhost:8000"

test:
	pnpm -r --if-present test
	cd services/intelligence && uv run pytest -q
	cd services/api && gradle test

lint:
	pnpm -r --if-present lint
	pnpm lint:contracts
	cd services/intelligence && uv run ruff check . && uv run ruff format --check .

build:
	pnpm -r --if-present build
	cd services/api && gradle bootJar

seed:
	docker compose exec -T postgres psql -U savebite -d savebite -f /seed/dev-seed.sql

down:
	docker compose --profile app down
