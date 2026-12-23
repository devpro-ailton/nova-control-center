#!/usr/bin/env bash
# Source somente de scripts neste projeto.
set -euo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
if ! command -v docker >/dev/null; then
    echo "Docker não encontrado. Instale o Docker Engine e o plugin Compose v2." >&2; exit 1
fi
if docker info >/dev/null 2>&1; then DOCKER=(docker)
else
    command -v sudo >/dev/null || { echo "Sem acesso ao Docker."; exit 1; }
    sudo docker info >/dev/null
    DOCKER=(sudo docker)
fi
"${DOCKER[@]}" compose version >/dev/null
COMPOSE=("${DOCKER[@]}" compose --project-name nova-control-center --project-directory "$ROOT" --env-file "$ROOT/.env" -f "$ROOT/compose.yaml")
