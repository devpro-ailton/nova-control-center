#!/usr/bin/env bash
set -euo pipefail
source "$(dirname -- "${BASH_SOURCE[0]}")/common.sh"
V4="$(realpath -e "${1:-$HOME/Downloads/NOVA_Control_Center_V4}")"
[[ "$V4" != "$ROOT" && -f "$V4/.env" && -f "$V4/compose.yaml" ]] || { echo "Diretório V4.0 inválido."; exit 1; }
grep -Fxq 'NCC_METRICS_DIR=/var/lib/nova-control-center' "$V4/.env" || { echo "Exige V4.0 live."; exit 1; }
unset NCC_PORT NCC_METRICS_DIR NCC_APP_KEY
OLD=("${DOCKER[@]}" compose --project-name nova-control-center --project-directory "$V4" --env-file "$V4/.env" -f "$V4/compose.yaml")
for service in api web; do
    cid="$("${OLD[@]}" ps -q "$service")"
    [[ -n "$cid" ]] || { echo "V4.0 não está em execução."; exit 1; }
    wd="$("${DOCKER[@]}" inspect --format '{{index .Config.Labels "com.docker.compose.project.working_dir"}}' "$cid")"
    image="$("${DOCKER[@]}" inspect --format '{{.Config.Image}}' "$cid")"
    [[ "$wd" == "$V4" && "$image" == "nova-control-center-$service:4.0.0" ]] || { echo "A instância ativa não é V4.0 informada."; exit 1; }
done
"${DOCKER[@]}" image inspect nova-control-center-api:4.0.0 nova-control-center-web:4.0.0 >/dev/null
"${DOCKER[@]}" volume inspect nova-control-center_history_data >/dev/null
sudo -v
if [[ -f .env ]]; then cmp -s .env "$V4/.env" || { echo ".env diferente; não sobrescrito."; exit 1; }
else install -m 0600 "$V4/.env" .env; fi
# Senha existente, nenhuma redefinição/novo bootstrap.
read -r -p "Usuário administrador [admin]: " username; username="${username:-admin}"
IFS= read -r -s -p "Senha atual do administrador: " password; echo
# Valida credenciais antes de construir ou trocar qualquer container.
response="$(printf '%s\n%s\n' "$username" "$password" | python3 -c 'import sys,json; print(json.dumps({"username":sys.stdin.readline().rstrip("\n"),"password":sys.stdin.readline().rstrip("\n")}))' | "${OLD[@]}" exec -T api curl -fsS -H 'Content-Type: application/json' --data-binary @- http://localhost:8080/api/v3/auth/login)" || { echo "Login V4.0 não validado."; exit 1; }
token="$(printf '%s' "$response" | python3 -c 'import sys,json,re; d=json.load(sys.stdin); assert d["user"]["role"]=="ADMIN" and not d["user"]["mustChange"]; assert re.fullmatch(r"[A-Za-z0-9_-]{43}",d["token"]); print(d["token"])')"
unset response
printf 'header = "Authorization: Bearer %s"\n' "$token" | "${OLD[@]}" exec -T api curl -fsS -K - -X POST http://localhost:8080/api/v3/auth/logout >/dev/null
unset token
echo "Construindo V5.0 sem interromper V4.0..."
"${COMPOSE[@]}" config --quiet
"${COMPOSE[@]}" build
# V5 does not modify/install host collectors or the V4 privileged executor.
echo "Coletores e executor existentes serão preservados."
switched=0
complete=0
cleanup(){
    rc=$?
    trap - EXIT INT TERM
    if [[ "$complete" != 1 ]]; then
        if [[ "$switched" == 1 ]]; then
            echo "V5.0 não validada. Restaurando os containers V4.0..."
            if "${OLD[@]}" up -d --wait --no-build && "${OLD[@]}" exec -T api curl -fsS http://localhost:8080/actuator/health; then
                echo; echo "V4.0 restaurada; histórico e contas preservados."
            else
                echo "Rollback não confirmado; execute scripts/rollback-v4.sh. Não remova volumes." >&2
            fi
        fi
    fi
    unset password username
    exit "$rc"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
switched=1
echo "Ativando V5.0: somente containers API e Web do Control Center."
"${COMPOSE[@]}" up -d --wait --no-build
printf '%s\n%s\n' "$username" "$password" | ./scripts/smoke-v5.sh --stdin
complete=1
echo "NOVA CONTROL CENTER V5.0 INSTALADA E VALIDADA"
echo "Gestão e alertas: http://localhost:$(sed -n 's/^NCC_PORT=//p' .env | head -n 1)/governance"
