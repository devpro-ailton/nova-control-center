# API V3.2

GET /api/v3/nova/overview — exclusivamente ADMIN, com token Bearer opaco do
Control Center. 401 sem token válido, 403 para outros perfis ou troca de senha
pendente. Cache-Control: no-store. 503 quando não há snapshot válido.

Resposta: sourceState LIVE ou STALE; ageSeconds; snapshot (schemaVersion 1,
collectedAt, localDay, monthStart, summary, users, plans, channels, models).
Em 503 sourceState UNAVAILABLE ou INVALID, snapshot nulo.
A estrutura completa é tipada em NovaSnapshot.java. Os números resultam de registros
de uso, não representam contabilização financeira nem decisão de autorização.

SQL: collector/nova-overview.sql. Transação somente leitura, timeout de
consulta 8s, de lock 2s, subprocesso com timeout 20s. O Java não usa JDBC no
PostgreSQL; recebe somente JSON com os campos definidos. H2 mantém funções da V2/V3.1.
