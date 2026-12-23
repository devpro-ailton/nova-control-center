# NOVA Control Center

**Monitoramento e administração restrita de infraestrutura de inteligência artificial.**

Projeto prático de conclusão da pós-graduação em Java e PHP (UNIBF), de Ailton Pantoja de Souza. Versão 5.0.0, validada no ambiente NOVA em 22 de dezembro de 2026.

O Control Center centraliza telemetria de um servidor Linux, histórico de métricas, controle de acesso, auditoria, operações Docker restritas e acompanhamento administrativo. Java concentra a API e as regras de negócio; PHP/Laravel implementa a aplicação web.

> Esta é uma edição de portfólio do código V5.0, sem credenciais, registros reais de clientes, snapshots, volumes ou configurações privadas. A implantação original é uma atualização de um ambiente V4 existente, **não um instalador autônomo para uso imediato**.

## Demonstração

![Visão geral: CPU, RAM, disco e GPU](docs/screenshots/visao-geral.png)

![Histórico de métricas](docs/screenshots/historico.png)

Capturas reais da aplicação V5.0 após a validação, selecionadas por não exibirem cadastro de clientes, segredos ou identificadores pessoais.

## Funcionalidades

- Coleta de CPU, RAM, disco, GPU NVIDIA, Docker, Ollama e uptime.
- Histórico persistente em H2 e gráficos por janela de tempo.
- Autenticação, perfis VIEWER, OPERATOR e ADMIN, e auditoria.
- Consulta administrativa de clientes, planos e consumo em transação PostgreSQL somente leitura.
- Fila de operações Docker com ações/alvos permitidos, confirmação e executor local.
- Governança: limiares configuráveis, incidentes e notas de acompanhamento armazenadas localmente.

## Arquitetura

```mermaid
flowchart LR
    U["Administrador / navegador"] --> P["PHP 8.4 / Laravel"]
    P -->|"HTTP + JSON"| J["Java 21 / Spring Boot"]
    J --> H["H2: histórico, identidade e governança"]
    L["Linux / coletores Python + systemd"] -->|"Snapshot JSON somente leitura"| J
    D["PostgreSQL NOVA"] -->|"READ ONLY"| L
    J -->|"Fila controlada"| E["Executor no host"]
    E -->|"Ações e alvos permitidos"| C["Docker"]
    E -->|"Resultado do pedido"| J
```

| Tecnologia | Aplicação no projeto |
|---|---|
| Java 21 / Spring Boot | API REST, validação, autorização, regras e persistência JDBC |
| PHP 8.4 / Laravel / Blade | Rotas, sessões, formulários, cliente HTTP e páginas |
| H2 | Histórico, contas, auditoria, incidentes e acompanhamento locais |
| PostgreSQL | Fonte administrativa consultada sem escrita |
| Python / systemd | Coletores e executor no host Linux |
| Docker Compose | Serviços isolados, rede interna e volume persistente |
| Maven / Composer | Build e dependências |

## Organização

```text
backend/    API Java, testes e persistência
frontend/   Aplicação web PHP/Laravel, CSS e JavaScript
collector/  Coleta de métricas, integração somente leitura e executor
deploy/     Unidades systemd
scripts/    Verificação, atualização e rollback
tests/      Testes Python e JavaScript
docs/       Contratos de API, documentação e evidências
```

## Validar o código localmente

Em Linux ou WSL, com Python 3, Bash e Node.js:

```bash
bash scripts/test-local.sh
```

Com Maven e JDK 21 instalados, o script também executa os testes Java. Com PHP instalado, realiza verificação de sintaxe PHP (não substitui a execução Laravel). Para reproduzir a compilação Java independentemente:

```bash
cd backend
mvn -B clean verify
```

## Implantação

A V5 foi desenvolvida como atualização da V4 live no ambiente NOVA. O procedimento original está em [INSTALACAO_V5.md](docs/INSTALACAO_V5.md). Exige Docker Compose v2, infraestrutura NOVA existente, diretório original da V4, volume H2, coletores e executor previamente configurados. O backend não tem porta publicada no host; o PHP é publicado em loopback. Não execute os scripts live num ambiente sem os respectivos pré-requisitos e autorização.

A versão de laboratório com dados sintéticos e instalador independente é um próximo passo, não uma funcionalidade entregue.

## Resultados e decisões

O smoke test de 22/12/2026 confirmou os fluxos essenciais e preservou **148 amostras históricas** durante a atualização da V4 para a V5. Foram verificados login, CSRF, autorização, auditoria, consulta PostgreSQL, governança, recusa de alvo Docker crítico e revogação no logout. Nenhuma parada/reinicialização real nem alteração de plano foi executada no teste.

O desenvolvimento incremental incluiu correção da dependência Docker Compose, verificação de hardware, rollback de autenticação, correção do POM e do contrato HTTP, e diagnóstico da versão ativa após um 404. Veja o [memorial técnico público](docs/MEMORIAL_TECNICO.md) e a [evolução da validação](docs/VALIDACAO_V5.txt).

## Limites e segurança

- A consulta de produção usa transação READ ONLY; isso não substitui uma conta dedicada com privilégio mínimo.
- O executor do host é privilegiado, embora Java e PHP não recebam o socket Docker.
- As métricas dependem da disponibilidade das fontes; lacunas não significam consumo zero.
- Não há garantia de SLA, teste de carga, auditoria independente de segurança ou cobrança automática.
- Nunca publique .env, chaves, tokens, bancos H2, snapshots ou capturas de clientes.

## Autor e contexto

**Ailton Pantoja de Souza** — projeto aplicado da pós-graduação em Java e PHP (UNIBF). Desenvolvimento com apoio de IA generativa, decisões de escopo, execução e validação no servidor pelo autor. O repositório público foi organizado para estudo e portfólio.

## English summary

NOVA Control Center is a practical postgraduate Java/PHP project for monitoring and restricted administration of a local AI infrastructure. Java 21 and Spring Boot provide the REST API and business rules; PHP/Laravel implements the web application. Linux collectors supply real metrics, H2 stores local history, and the production PostgreSQL database is queried in read-only transactions. Version 5.0 was functionally validated on the author's server; standalone lab deployment, load testing and independent security review remain future work.
