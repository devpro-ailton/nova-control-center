# NOVA Control Center — V2.0

**Projeto prático de pós-graduação em Java e PHP — UNIBF**  
Autor: Ailton Pantoja de Souza

A V2 preserva o dashboard em tempo real da V1. Adiciona histórico e gráficos, disponibilidade observada e registro de episódios de alerta.

## Como atualizar a V1 já instalada

**Não descompacte por cima da pasta V1.** Este ZIP tem uma pasta independente `NOVA_Control_Center_V2`. Mantenha `~/Downloads/NOVA_Control_Center` intacta para rollback.

Transfira o ZIP para ~/Downloads do servidor e execute:

```bash
cd ~/Downloads
unzip NOVA_Control_Center_V2.zip
cd NOVA_Control_Center_V2
chmod +x scripts/*.sh
./scripts/upgrade-v2.sh "$HOME/Downloads/NOVA_Control_Center"
```

O upgrade:
1. Confere se a V1 está ativa, a configuração e as duas imagens anteriores.
2. Copia o .env existente com permissões privadas (sem imprimir a chave).
3. Constrói as imagens V2 com tags independentes; a V1 continua operacional durante a compilação.
4. Cria e prepara exclusivamente o volume `nova-control-center_history_data`.
5. Recria apenas os dois containers do projeto nova-control-center. O timer e o coletor do host são mantidos.
6. Executa o smoke da V1 e o smoke do histórico (aguarda a primeira amostra real).
7. Se a V2 falhar após a troca, tenta voltar automaticamente às imagens da V1. Nenhum volume de dados será apagado.

**O build pode consumir CPU/RAM temporariamente; execute em horário de baixa demanda da NOVA.** A troca causa uma breve indisponibilidade só do Control Center.

### Conferência

```bash
./scripts/status.sh
./scripts/smoke-v2.sh
sudo docker ps
```

O esperado é `SMOKE TEST OK`, `H2 READY`, `API histórica OK`, `Dashboard histórico OK`, `Gráficos locais OK` e `SMOKE V2 OK`.

O mesmo túnel SSH e a mesma porta da V1 continuam sendo usados. Abra http://localhost:8095 e clique em **Histórico e gráficos** ou acesse http://localhost:8095/history. Se a instalação original usava outra porta, ela foi preservada.

**O histórico inicia a partir da V2.** A primeira amostra não constitui uma série temporal completa. Não há reconstrução de métricas anteriores à instalação; os gráficos preenchem com lacunas o tempo sem dados.

## Rollback manual (se precisar)

A V1 está na pasta original e suas imagens não são sobrescritas:

```bash
cd ~/Downloads/NOVA_Control_Center_V2
./scripts/rollback-v1.sh "$HOME/Downloads/NOVA_Control_Center"
```

O volume de histórico é preservado. Não execute `docker compose down -v`, `docker volume prune` ou comandos globais de limpeza.

## Arquitetura V2

```mermaid
flowchart LR
  H[Host Linux / NVIDIA / Docker / Ollama] --> C[Coletor V1 - systemd]
  C --> S[metrics.json]
  S -->|somente leitura| J[API Java Spring Boot]
  J -->|snapshot LIVE único| DB[(H2 embarcado / volume dedicado)]
  DB --> J
  J -->|REST interna| P[PHP Laravel]
  P --> U[Dashboard local / túnel SSH]
```

O H2 é um banco SQL embarcado na JVM. O arquivo do banco fica no volume exclusivo da API e não escuta nenhuma porta. Não existe alteração ou conexão com o PostgreSQL da NOVA. A V2 usa a mesma porta local e os mesmos limites de runtime da V1: API 512 MiB/1 CPU, PHP 256 MiB/0,75 CPU.

## Histórico

| Período | Intervalo de agregação | Método |
|---|---:|---|
| 1 hora | 1 minuto | Média das amostras válidas |
| 24 horas | 10 minutos | Média |
| 7 dias | 1 hora | Média |
| 30 dias | 3 horas | Média |

A API verifica o snapshot a cada 10 segundos, mas persiste cada timestamp real apenas uma vez. A frequência real é determinada pelo timer do coletor V1, aproximadamente 30 segundos após o fim da coleta. As janelas são alinhadas ao tempo Unix e exibidas em horário de Porto Velho. Dados ausentes permanecem nulos (lacunas no gráfico). Não há interpolação, nem preenchimento de valores faltantes.

As métricas são mantidas por 35 dias; a limpeza lógica ocorre aproximadamente de hora em hora. A retenção não garante compactação imediata do arquivo físico H2. A base guarda CPU, RAM e disco em porcentagem; GPU em utilização/VRAM percentual e temperatura em °C; estados e contadores dos serviços. Não persiste comandos de containers, logs, tokens, credenciais, prompts ou dados pessoais de usuários.

A disponibilidade de um container é a proporção de amostras conhecidas em que ele estava em execução; não é SLA e não prova que todos os endpoints funcionam. Serviços opcionais são identificados. Docker e Ollama são avaliados por resposta observada. Alertas usam episódios abertos/encerrados e não multiplicam um mesmo sinal a cada amostra. Alertas abertos são preservados até nova evidência; episódios encerrados há mais de 35 dias são removidos.

## Instalação independente (se não houver V1)

Em servidor sem uma instância existente do Control Center:

```bash
./scripts/install.sh live
./scripts/smoke-v2.sh
```

Para apresentação sem dados reais, em cópia limpa e sem serviço concorrente:

```bash
./scripts/install.sh demo
./scripts/smoke-v2.sh
```

O modo DEMO mantém o dashboard da V1 com dados simulados e **não** preenche dados fictícios no histórico. Use o modo real para apresentar as séries históricas.

## Diagnóstico

No diretório V2:

```bash
./scripts/status.sh
sudo docker compose --project-name nova-control-center logs --tail=120 api web
sudo journalctl -u nova-control-center-collector.service -n 30 --no-pager
sudo docker volume inspect nova-control-center_history_data
```

Se a V2 não inicia, o script de upgrade tenta o rollback. Não altere permissões dos volumes dos outros serviços. Não remova o banco do histórico. Para testar persistência após a instalação, registre o contador antes e depois de uma reinicialização somente do container api do Control Center (procedimento opcional; pode causar breve indisponibilidade do painel):

```bash
./scripts/status.sh
sudo docker compose --project-name nova-control-center restart api
./scripts/smoke-v2.sh
./scripts/status.sh
```

Nenhum comando de administração de containers NOVA, autenticação própria, notificações externas ou gestão de backups foi adicionado nesta versão. O painel continua somente em loopback e deve ser acessado via SSH/Tailscale, não publicado na internet.

## Testes

Os testes de integração da V1 foram executados com sucesso pelo autor no servidor NOVA em 22/12/2026. A V2 passou nos testes locais do coletor e gráficos e na compilação parcial da lógica Java. Os testes JUnit completos (incluindo H2 real), compilação Maven/Laravel e smoke V2 são obrigatórios no ambiente real antes de considerá-la validada.

Documentação: [Projeto TCC](docs/PROJETO_TCC.md), [Contrato V2](docs/CONTRATO_API_V2.md), [Validação V2](docs/VALIDACAO_V2.txt). Os documentos V1 foram preservados para registrar a evolução.

Referências: https://www.h2database.com/html/features.html e https://docs.spring.io/spring-framework/reference/integration/scheduling.html.
