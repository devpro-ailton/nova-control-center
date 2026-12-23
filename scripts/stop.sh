#!/usr/bin/env bash
set -euo pipefail
source "$(dirname -- "${BASH_SOURCE[0]}")/common.sh"
[[ -f .env ]] || { echo "Projeto ainda não configurado."; exit 1; }
sudo systemctl disable --now nova-control-center-ops.timer
sudo systemctl stop nova-control-center-ops.service
"${COMPOSE[@]}" down
if grep -Fxq 'NCC_METRICS_DIR=/var/lib/nova-control-center' .env; then
    sudo systemctl disable --now nova-control-center-collector.timer
    sudo systemctl stop nova-control-center-collector.service
    sudo systemctl disable --now nova-control-center-nova-ro.timer
    sudo systemctl stop nova-control-center-nova-ro.service
fi
echo "Somente NOVA Control Center foi parado. Arquivos de configuração e snapshot foram preservados."
