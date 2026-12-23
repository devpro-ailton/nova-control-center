# Projeto prático — NOVA Control Center

**Instituição:** UNIBF  
**Curso:** Pós-graduação em Java e PHP  
**Autor:** Ailton Pantoja de Souza  
**Versão:** 1.0 — protótipo desenvolvido para validação  
**Data:** 22/12/2026

## Tema

Desenvolvimento de um sistema web de monitoramento e administração de infraestrutura de inteligência artificial utilizando Java e PHP.

## Problema

A NOVA combina serviços de inteligência artificial, banco de dados, automação e pesquisa em um servidor Linux. A investigação manual de disponibilidade e consumo de recursos exige a execução de comandos separados. Um painel centralizado poderá padronizar e agilizar a consulta; sua efetividade ainda deverá ser medida após a implantação.

## Objetivo geral

Construir e validar um sistema de monitoramento da infraestrutura da NOVA, utilizando Java na API e nas regras de monitoramento e PHP na aplicação web.

## Objetivos específicos

- Implementar API REST em Java e Spring Boot.
- Separar a coleta de métricas da camada de apresentação.
- Desenvolver dashboard PHP/Laravel consumindo a API.
- Identificar estados anormais de serviços e recursos.
- Empregar Docker Compose para isolar os componentes.
- Validar comportamento em condições normais e de falha.
- Documentar etapas necessárias para execução e reprodução.

## Metodologia

Processo incremental: levantamento de requisitos do ambiente NOVA, arquitetura e contrato de API, implementação, testes unitários, implantação isolada, testes de integração e avaliação do painel. A V1 monitora a última coleta e serviços cadastrados. A instalação será verificada no ambiente real pelo autor.

## Requisitos funcionais V1

RF01 — Exibir CPU, memória, disco raiz e uptime.  
RF02 — Exibir GPU NVIDIA, quando disponível.  
RF03 — Consultar estado Docker, apenas para nomes conhecidos.  
RF04 — Consultar Ollama local e modelos carregados.  
RF05 — Calcular idade das amostras e sinalizar atraso e ausência.  
RF06 — Exibir alertas com limites iniciais.  
RF07 — Diferenciar dados reais e de demonstração.  
RF08 — Disponibilizar API REST para a camada de apresentação.

## Requisitos não funcionais

RNF01 — Não publicar a porta Java; painel somente via loopback.  
RNF02 — Java e PHP sem acesso ao socket Docker.  
RNF03 — Não coletar tokens, comandos, variáveis de ambiente ou logs de containers.  
RNF04 — Limites de runtime e projeto Compose independente.  
RNF05 — Exibir dados indisponíveis, sem números inventados.  
RNF06 — Código organizado, documentação e testes reproduzíveis.  
RNF07 — Somente leitura nesta versão.

## Avaliação

| Caso | Evidência |
| --- | --- |
| Coleta host Linux | Teste local aprovado |
| Docker indisponível | Teste local aprovado |
| Filtro de containers e dados sensíveis | Teste local aprovado |
| GPU ausente | Teste local aprovado |
| GPU múltipla e valores ausentes | Teste local aprovado |
| Ollama parcial | Teste local aprovado |
| Exportação atômica | Teste local aprovado |
| Amostra DEMO e contrato versão 1 | Teste local aprovado |
| Java/JUnit: validação, alertas, tamanho e atraso | A executar no build Docker |
| Integração Java/PHP | Pendente no servidor |
| Infraestrutura NOVA preservada | Pendente de verificação no servidor |

Não são relatados resultados de implantação ou ganhos de eficiência ainda inexistentes.

## Entrega e apresentação

1. Apresentar o problema de administração da NOVA.
2. Explicar a arquitetura e as funções de Java, PHP e do coletor.
3. Mostrar o painel em modo DEMO, identificando dados simulados.
4. Após instalação real, apresentar métricas do servidor e executar o smoke.
5. Mostrar a classificação de amostras e alertas em Java, e o controlador PHP que consulta a API.
6. Apresentar as limitações e o plano de evolução.

## Limitações da V1

Sem histórico, gráficos temporais, login ou RBAC, alertas externos, consulta ao PostgreSQL da NOVA, administração de containers ou gestão de backups. O servidor PHP de desenvolvimento é destinado a demonstração local; para produção será necessário servidor web adequado, autenticação e TLS. O coletor depende das interfaces do host e consulta somente containers listados. Limites de alerta são parâmetros iniciais, não inferências inteligentes.

## Conclusão provisória

A V1 implementa os componentes básicos de uma aplicação web de monitoramento de IA em Java e PHP. Os testes locais verificaram partes do coletor. Para concluir a avaliação prática, execute o build e a integração Docker, registrando os resultados reais.
