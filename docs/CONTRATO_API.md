# Contrato da API — V1

A API não publica porta no host. Na rede Compose: http://api:8080.

## GET /api/v1/overview

HTTP 200 quando existe snapshot válido, incluindo STALE ou DEMO. HTTP 503 se a amostra não existe ou é inválida.

| Campo | Significado |
| --- | --- |
| sourceState | LIVE, DEMO, STALE, UNAVAILABLE, INVALID |
| message | Descrição da situação |
| ageSeconds | Idade em segundos; null sem amostra válida |
| health | OK, ATTENTION, UNKNOWN |
| metrics | Snapshot versão 1; null se indisponível |
| summary | tracked, running, healthy, attention |
| signals | Alertas da amostra com level, code e message |

Campos métricos em camelCase. CPU e RAM de containers vêm de Docker Stats; CPU pode superar 100% em uso de mais de um núcleo. Memória do host em bytes; VRAM em MiB. Ausência de valor é null, nunca zero fabricado. collectedAt é UTC ISO 8601. O arquivo é lido com limite de 256 KiB, parseado e validado no Java. Amostras > 120 s recebem STALE e saúde UNKNOWN, mas continuam visíveis com aviso.

## GET /actuator/health

Indica se o processo Spring responde. Não garante a coleta externa.

## GET /health (PHP)

Indica se o aplicativo PHP responde. O smoke valida ambos e a fonte de dados.
