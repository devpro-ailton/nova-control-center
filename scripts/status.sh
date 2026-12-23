#!/usr/bin/env bash
set -euo pipefail
source "$(dirname -- "${BASH_SOURCE[0]}")/common.sh"
[[ -f .env ]] || { echo "Execute o upgrade primeiro."; exit 1; }
"${COMPOSE[@]}" ps
"${COMPOSE[@]}" exec -T api curl -fsS http://localhost:8080/actuator/health
echo
systemctl list-timers nova-control-center-collector.timer nova-control-center-nova-ro.timer nova-control-center-ops.timer --no-pager
echo "Histórico e contas estão protegidos; execute ./scripts/smoke-v5.sh para validar usando seu login."
