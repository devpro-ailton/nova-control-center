# API V5 — governança

Todas as rotas requerem token de administrador do Control Center (RBAC, 401/403).
GET /api/v5/governance: configuração e revisão, estado/última avaliação,
incidentes, contagens, notas e análise da amostra recente de consumo.
PUT /api/v5/governance/settings: {thresholds:{cpu,memory,disk,gpuTemp,vram,dailyBeta,monthlyTokens},revision}.
Limiares percentuais entre 1 e 100; GPU temperatura entre 30 e 100. 204 em sucesso,
400 em dado inválido, 409 em revisão antiga.
POST /api/v5/governance/incidents/{id}/ack: 204 em reconhecimento, 409 se já
reconhecido/encerrado/inexistente.
POST /api/v5/governance/followups: {subjectType:"CLIENT"|"PLAN", reference,
snapshotAt, note}. 201 em criação, 409 se referência ambígua, ausente ou amostra
alterada, 503 se coleta não está LIVE.
GET retorna Cache-Control no-store. PHP protege formulários com CSRF.
Todos os POST/PUT desta API só gravam no banco H2 de governança do Control Center.
A avaliação automática não chama operações Docker nem APIs de cobrança/alteração
de clientes. Os resultados de consumo são observados em logs e não saldo autorizado.
