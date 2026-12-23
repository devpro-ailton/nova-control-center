# API V4.0 — operações
GET /api/v4/operations — ADMIN somente. Retorna sourceState READY/STALE/UNAVAILABLE,
snapshot de estados e histórico e lista de slots na fila. Não executa comandos.
POST /api/v4/operations — ADMIN somente, JSON com target, action, confirmation.
Exemplo: {"target":"nova-searxng","action":"RESTART","confirmation":"REINICIAR nova-searxng"}.
202: pedido aceito e enfileirado, não comando executado. 400: alvo, ação ou confirmação
inválida; 401: autenticação ausente/inválida; 403: não ADMIN; 409: fila ocupada ou estado
incompatível; 429: cooldown; 503: executor indisponível ou erro ao registrar.
Resultados do executor: RUNNING, SUCCESS, REJECTED, UNKNOWN. Sem repetição automática.
O teste de fumaça envia apenas uma operação proibida (nova-postgres), que deve receber
400 sem criar tarefa; não envia nenhum pedido válido de controle.
