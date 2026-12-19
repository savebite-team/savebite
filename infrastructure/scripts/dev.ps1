param([Parameter(Mandatory = $true)][ValidateSet("setup", "dev", "test", "lint", "build", "seed", "down")] [string]$Command)

$ErrorActionPreference = "Stop"
$root = Resolve-Path "$PSScriptRoot/../.."
Set-Location $root

switch ($Command) {
    "setup" {
        pnpm install
        Push-Location services/intelligence; uv sync; Pop-Location
    }
    "dev" {
        docker compose --profile app up --build -d
        Write-Host "Web: http://localhost:5173  API: http://localhost:8080  ML: http://localhost:8000"
    }
    "test" {
        pnpm -r --if-present test
        Push-Location services/intelligence; uv run pytest -q; Pop-Location
        Push-Location services/api; gradle test; Pop-Location
    }
    "lint" {
        pnpm -r --if-present lint
        pnpm lint:contracts
        Push-Location services/intelligence; uv run ruff check .; Pop-Location
    }
    "build" {
        pnpm -r --if-present build
        Push-Location services/api; gradle bootJar; Pop-Location
    }
    "seed" {
        Get-Content infrastructure/docker/dev-seed.sql | docker compose exec -T postgres psql -U savebite -d savebite
    }
    "down" { docker compose --profile app down }
}
