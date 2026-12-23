#!/usr/bin/env bash
set -euo pipefail
if [[ "${1:-}" == "--stdin" ]]; then
    IFS= read -r username; IFS= read -r password
fi
source "$(dirname -- "${BASH_SOURCE[0]}")/common.sh"
[[ -f .env ]] || { echo "Projeto ainda não configurado."; exit 1; }
PORT="$(sed -n 's/^NCC_PORT=//p' .env | head -n 1)"
api_code(){ "${COMPOSE[@]}" exec -T api curl -sS -o /dev/null -w '%{http_code}' "http://localhost:8080$1"; }
[[ "$(api_code /actuator/health)" == 200 ]]
[[ "$(api_code /api/v1/overview)" == 401 ]]
[[ "$(api_code /api/v2/history/status)" == 401 ]]
[[ "$(api_code /api/v3/accounts)" == 401 ]]
[[ "$(api_code /api/v3/nova/overview)" == 401 ]]
[[ "$(api_code /api/v4/operations)" == 401 ]]
[[ "$(api_code /api/v5/governance)" == 401 ]]
echo "API Java UP, endpoints protegidos sem token."
code="$(curl -sS -o /dev/null -w '%{http_code}' "http://127.0.0.1:$PORT/")"
[[ "$code" == 302 || "$code" == 303 ]] || { echo "Painel não redirecionou para login."; exit 1; }
curl -fsS "http://127.0.0.1:$PORT/login" | python3 -c 'import sys; h=sys.stdin.read(); assert "Entrar" in h and "_token" in h; print("Login PHP e CSRF OK")'
if [[ "${1:-}" != "--stdin" ]]; then
    read -r -p "Usuário administrador [admin]: " username; username="${username:-admin}"
    IFS= read -r -s -p "Senha do administrador: " password; echo
fi
# As credenciais são transmitidas por stdin, não nos argumentos de curl ou no log.
response="$(printf '%s\n%s\n' "$username" "$password" | python3 -c 'import sys,json; print(json.dumps({"username":sys.stdin.readline().rstrip("\n"),"password":sys.stdin.readline().rstrip("\n")}))' | "${COMPOSE[@]}" exec -T api curl -fsS -H 'Content-Type: application/json' --data-binary @- http://localhost:8080/api/v3/auth/login)"
token="$(printf '%s' "$response" | python3 -c 'import sys,json,re; d=json.load(sys.stdin); assert d["user"]["role"]=="ADMIN" and not d["user"]["mustChange"]; assert re.fullmatch(r"[A-Za-z0-9_-]{43}",d["token"]); print(d["token"])')"
unset response
authed(){ printf 'header = "Authorization: Bearer %s"\n' "$token" | "${COMPOSE[@]}" exec -T api curl -fsS -K - "$@"; }
scratch="$(mktemp -d)"
jar="$scratch/cookies"
page="$scratch/page.html"
csrf=""
php_authenticated=false
php_logout(){
    if [[ "$php_authenticated" == true && -n "$csrf" ]]; then
        printf '%s' "$csrf" | python3 -c 'import sys,urllib.parse; print(urllib.parse.urlencode({"_token":sys.stdin.read()}),end="")' | curl -sS -b "$jar" -c "$jar" -o /dev/null -H 'Content-Type: application/x-www-form-urlencoded' --data-binary @- "http://127.0.0.1:$PORT/logout" || true
    fi
}
cleanup(){
    php_logout
    if [[ -n "${token:-}" ]]; then authed -X POST http://localhost:8080/api/v3/auth/logout >/dev/null 2>&1 || true; fi
    rm -rf "$scratch"; unset password token response
}
trap cleanup EXIT
extract_csrf(){
    python3 - "$page" <<'PYCSRF'
from html.parser import HTMLParser
import sys
class Parser(HTMLParser):
    value=None
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if tag=="input" and a.get("name")=="_token": self.value=a.get("value")
p=Parser();p.feed(open(sys.argv[1],encoding="utf-8").read())
assert p.value
print(p.value)
PYCSRF
}
curl -fsS -c "$jar" "http://127.0.0.1:$PORT/login" -o "$page"
csrf="$(extract_csrf)"
login_code="$(printf '%s\n%s\n%s\n' "$username" "$password" "$csrf" | python3 -c 'import sys,urllib.parse; print(urllib.parse.urlencode({"username":sys.stdin.readline().rstrip("\n"),"password":sys.stdin.readline().rstrip("\n"),"_token":sys.stdin.readline().rstrip("\n")}),end="")' | curl -sS -b "$jar" -c "$jar" -o /dev/null -w '%{http_code}' -H 'Content-Type: application/x-www-form-urlencoded' --data-binary @- "http://127.0.0.1:$PORT/login")"
unset password
[[ "$login_code" == 302 || "$login_code" == 303 ]]
php_authenticated=true
curl -fsS -b "$jar" -c "$jar" "http://127.0.0.1:$PORT/" -o "$page"
python3 - "$page" <<'PYDASH'
import sys
h=open(sys.argv[1],encoding="utf-8").read()
assert "Visão geral" in h and "Dados reais" in h and "Sair" in h
print("Sessão PHP autenticada e dashboard LIVE OK")
PYDASH
csrf="$(extract_csrf)"
curl -fsS -b "$jar" "http://127.0.0.1:$PORT/history?period=1h" | python3 -c 'import sys; h=sys.stdin.read(); assert "Histórico de métricas" in h and "Recursos do host" in h; print("Histórico PHP autorizado")'
curl -fsS -b "$jar" "http://127.0.0.1:$PORT/accounts" | python3 -c 'import sys; assert "Criar usuário" in sys.stdin.read(); print("Administração PHP autorizada")'
curl -fsS -b "$jar" "http://127.0.0.1:$PORT/nova" | python3 -c 'import sys; h=sys.stdin.read(); assert "Clientes NOVA" in h and "Dados reais" in h and "Planos e permissões" in h; print("Clientes NOVA PHP OK")'
curl -fsS -b "$jar" "http://127.0.0.1:$PORT/operations" | python3 -c 'import sys; h=sys.stdin.read(); assert "Operações Docker" in h and "Executor disponível" in h and "Open WebUI" in h and "SearXNG" in h; print("Operações Docker PHP OK")'
curl -fsS -b "$jar" "http://127.0.0.1:$PORT/governance" | python3 -c 'import sys; h=sys.stdin.read(); assert "Gestão e alertas" in h and "Limiares configuráveis" in h and "Registrar acompanhamento" in h; print("Gestão e alertas PHP OK")'
php_logout
php_authenticated=false
code="$(curl -sS -b "$jar" -o /dev/null -w '%{http_code}' "http://127.0.0.1:$PORT/")"
[[ "$code" == 302 || "$code" == 303 ]]
echo "Logout PHP OK"
authed http://localhost:8080/api/v3/auth/me | python3 -c 'import sys,json; u=json.load(sys.stdin); assert u["role"]=="ADMIN"; print("Identidade ADMIN validada")'
authed http://localhost:8080/api/v1/overview | python3 -c 'import sys,json; d=json.load(sys.stdin); assert d["sourceState"]=="LIVE"; print("Dashboard LIVE autorizado")'
authed http://localhost:8080/api/v2/history/status | python3 -c 'import sys,json; d=json.load(sys.stdin); assert d["state"]=="READY" and d["samples"]>0; print("Histórico H2 preservado —",d["samples"],"amostras")'
authed http://localhost:8080/api/v3/accounts | python3 -c 'import sys,json; d=json.load(sys.stdin); assert any(u["role"]=="ADMIN" and u["active"] for u in d); assert all("passwordHash" not in u and "password" not in u for u in d); print("Contas locais OK")'
authed http://localhost:8080/api/v3/audit | python3 -c 'import sys,json; d=json.load(sys.stdin); assert any(x["action"]=="LOGIN" and x["outcome"]=="SUCCESS" for x in d); print("Auditoria OK")'
authed http://localhost:8080/api/v3/nova/overview | python3 -c 'import sys,json; d=json.load(sys.stdin); assert d["sourceState"]=="LIVE"; s=d["snapshot"]; assert s["schemaVersion"]==1 and s["summary"]["userCount"]>=len(s["users"]); assert all(set(u)=={"reference","displayName","status","subscriptionStatus","planCode","planActive","dailyLimit","monthlyLimit","todayRequests","betaAcceptedToday","monthRequests","monthRecords","inputTokens","outputTokens"} for u in s["users"]); print("PostgreSQL NOVA somente leitura — clientes, planos e consumo OK")'
invalid="$(printf 'header = "Authorization: Bearer %s"\n' "$token" | "${COMPOSE[@]}" exec -T api curl -sS -K - -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' --data-binary '{"target":"nova-postgres","action":"STOP","confirmation":"PARAR nova-postgres"}' http://localhost:8080/api/v4/operations)"
[[ "$invalid" == 400 ]]
echo "Alvo crítico recusado sem execução"
authed http://localhost:8080/api/v4/operations | python3 -c 'import sys,json; d=json.load(sys.stdin); assert d["sourceState"]=="READY"; assert {s["target"] for s in d["snapshot"]["services"]}=={"nova-webui","nova-searxng"}; assert all(s["state"]!="UNKNOWN" for s in d["snapshot"]["services"]); print("Executor Docker disponível; nenhum comando de controle executado")'
ready=0
for attempt in $(seq 1 12); do
    if authed http://localhost:8080/api/v5/governance | python3 -c 'import sys,json; d=json.load(sys.stdin); assert d["evaluatorState"]=="READY" and d["consumption"]["sourceState"]=="LIVE" and d["settings"]["revision"]>=1; assert isinstance(d["incidents"],list) and isinstance(d["followups"],list); print("Governança H2 OK — alertas, limiares e acompanhamento")'; then ready=1; break; fi
    sleep 3
done
[[ "$ready" == 1 ]]
invalid_settings="$(printf 'header = "Authorization: Bearer %s"\n' "$token" | "${COMPOSE[@]}" exec -T api curl -sS -K - -o /dev/null -w '%{http_code}' -X PUT -H 'Content-Type: application/json' --data-binary '{"thresholds":{"cpu":0,"memory":90,"disk":85,"gpuTemp":80,"vram":90,"dailyBeta":80,"monthlyTokens":80},"revision":1}' http://localhost:8080/api/v5/governance/settings)"
[[ "$invalid_settings" == 400 ]]
echo "Limiares inválidos recusados; nenhum cliente/plano alterado"
authed -X POST http://localhost:8080/api/v3/auth/logout >/dev/null
revoked="$(printf 'header = "Authorization: Bearer %s"\n' "$token" | "${COMPOSE[@]}" exec -T api curl -sS -K - -o /dev/null -w '%{http_code}' http://localhost:8080/api/v3/auth/me)"
[[ "$revoked" == 401 ]]
unset token
rm -rf "$scratch"
trap - EXIT
echo "Logout e revogação OK"
echo "SMOKE V5.0 OK"
