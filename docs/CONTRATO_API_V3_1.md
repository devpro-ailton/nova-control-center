# Contrato V3.1 — autenticação e perfis locais

Todos os endpoints API V1 e V2 são preservados, mas agora exigem Bearer válido e papel ADMIN, OPERATOR ou VIEWER. Não há publicação da API no host.

| Método | Endpoint | Acesso |
|---|---|---|
| GET | /actuator/health | Healthcheck interno não autenticado |
| POST | /api/v3/auth/login | Username + password; retorna token opaco, user e expiresAt |
| GET | /api/v3/auth/me | Autenticado |
| POST | /api/v3/auth/logout | Autenticado |
| POST | /api/v3/auth/password | Autenticado; currentPassword e password |
| GET | /api/v3/accounts | ADMIN |
| POST | /api/v3/accounts | ADMIN; username, displayName, role, password |
| PUT | /api/v3/accounts/{name} | ADMIN; role, active |
| POST | /api/v3/accounts/{name}/reset | ADMIN; password |
| GET | /api/v3/audit | ADMIN ou OPERATOR |

Após login, token de 43 caracteres URL-safe só trafega entre a camada PHP e Java e é salvo na sessão PHP em arquivo. O banco Java grava hash SHA-256, não o token bruto. Contas com mustChange só têm autoridade ROLE_PASSWORD_CHANGE: login, me, troca de senha e logout; acesso a métricas e administração retorna 403.

HTTP 401 sem token válido; 403 sem papel; 400 dados inválidos; 409 conflito; 429 limite de tentativa; 503 banco indisponível. As mensagens não incluem credenciais.

## H2 local ncc-auth

- ncc_user: username, display_name, role_name, is_active, must_change, password_hash, created_ts.
- ncc_session: token_hash, username, expires_ts, last_seen_ts.
- ncc_audit: event_id, event_ts, actor, event_action, event_target, outcome.

SQL parametrizado e transações para mudanças de conta/sessão/auditoria. A autenticação de contas clientes da NOVA permanece intocada. Não é banco em rede.
