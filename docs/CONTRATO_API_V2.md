# Contrato da API V2

A API Java permanece interna, no serviço http://api:8080. Os endpoints V1 são preservados.

## GET /api/v2/history?period=24h
Valores permitidos: 1h, 24h, 7d, 30d. Outros retornam HTTP 400. Se o banco estiver indisponível, HTTP 503.

| Campo | Conteúdo |
|---|---|
| period, from, to, bucketSeconds | Janela solicitada (timestamps epoch UTC em segundos) e resolução |
| retentionDays | Retenção lógica de métricas (35 dias) |
| sampleCount, latestTimestamp | Quantidade e amostra mais recente no período; timestamp null se vazio |
| host | Pontos da média CPU (%), memória (%) e disco (%) por bucket, com contagem de amostras |
| gpus | Séries separadas por índice/nome da GPU observada: utilização (%), VRAM (%) e temperatura (°C) |
| observations | Quantidade de amostras com Docker/Ollama acessíveis e total |
| services | Total de amostras, conhecidas, em execução, desconhecidas, unhealthy, proporção em execução e indicador de serviço esperado |
| alerts | Até 100 episódios com id, code, level, message, firstSeen, lastSeen, resolvedAt (null para aberto) |

Buckets sem valores possuem null e contagem zero. Dados de demonstração não são gravados. A fonte LIVE precisa passar pela validação do SnapshotService V1. O identificador da amostra é seu timestamp; amostras duplicadas ou anteriores à última registrada não são reinseridas.

## GET /api/v2/history/status

{state: READY, samples: 0 ou mais, latestTimestamp: null ou timestamp, retentionDays: 35}.

Retorna READY para o banco acessível, não necessariamente para a coleta atual; o smoke também exige uma amostra recente no modo LIVE. HTTP 503 em falhas do banco.

## Tabelas H2

- metric_sample: chave primária sample_ts, métricas agregáveis e flags Docker/Ollama.
- gpu_sample: chave composta sample_ts e gpu_key; referência à amostra, exclusão em cascata.
- service_sample: sample_ts e service_name; status, healthcheck e recursos do container.
- history_alert: identificador do episódio, chave do sinal, código/mensagem, primeira/última ocorrência e encerramento.

A coleta periódica e a deduplicação são implementadas em Java. A camada PHP consulta apenas a API e apresenta os dados. SQL parametrizado; os períodos são limitados a quatro valores, sem consultas executadas a partir de entrada livre.
