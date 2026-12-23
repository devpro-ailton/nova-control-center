#!/usr/bin/env bash
set -euo pipefail
source "$(dirname -- "${BASH_SOURCE[0]}")/common.sh"
V4="$(realpath -e "${1:-$HOME/Downloads/NOVA_Control_Center_V4}")"
[[ -f "$V4/.env" && -f "$V4/compose.yaml" && "$V4" != "$ROOT" ]]
grep -Fq 'nova-control-center-api:4.0.0' "$V4/compose.yaml"
grep -Fq 'nova-control-center-web:4.0.0' "$V4/compose.yaml"
unset NCC_PORT NCC_METRICS_DIR NCC_APP_KEY
"${DOCKER[@]}" image inspect nova-control-center-api:4.0.0 nova-control-center-web:4.0.0 >/dev/null
"${DOCKER[@]}" volume inspect nova-control-center_history_data >/dev/null
"${DOCKER[@]}" compose --project-name nova-control-center --project-directory "$V4" --env-file "$V4/.env" -f "$V4/compose.yaml" up -d --wait --no-build
echo "V4.0 restaurada sem remover volumes. O banco de governança V5 também permanece no volume; os coletores e executor continuam."
