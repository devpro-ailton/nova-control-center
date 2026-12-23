# Projeto prático — NOVA Control Center — evolução V2

**Instituição:** UNIBF  
**Curso:** Pós-graduação em Java e PHP  
**Autor:** Ailton Pantoja de Souza  
**Versão:** 2.0 (desenvolvida; validação integrada pendente)  
**Data:** 22/12/2026

## Tema

Desenvolvimento de um sistema web de monitoramento e administração de infraestrutura de inteligência artificial utilizando Java e PHP.

## Contexto e objetivo

A infraestrutura NOVA hospeda serviços de IA e automação em Linux. A consulta manual de recursos exige diversos comandos. O projeto cria uma interface integrada em Java e PHP para monitorar o host, registrar métricas e investigar o comportamento dos serviços. O trabalho é um projeto prático incremental; não são atribuídos ganhos de eficiência ou resultados não medidos.

## V1 — resultados reais

Em 22/12/2026, o autor executou os testes no Ubuntu NOVA e apresentou a captura do painel:

- API Java: UP (healthcheck saudável).
- Snapshot LIVE (idade 24 segundos no smoke).
- PHP: UP; Dashboard OK; SMOKE TEST OK.
- Sete nomes monitorados, cinco containers NOVA preexistentes em execução.
- Os cinco containers preexistentes continuavam em execução havia 30 horas, sem indicação de reinício causado pela instalação.
- Painel exibiu 32 CPUs lógicas, aproximadamente 30,5 GiB de RAM reconhecida, disco raiz de 1.007,4 GiB, GPU RTX 3070 de 8 GiB; os comandos lscpu, free, dmidecode, nvidia-smi e lspci confirmaram o i9-14900K, dois módulos de 16 GB e RTX 3070.

A validação é de funcionamento e integração; não é auditoria completa de segurança, carga ou disponibilidade.

## V2 — objetivos específicos

- Persistir snapshots LIVE, deduplicados por timestamp, usando Java/JDBC e H2 independente.
- Agregar séries de CPU, RAM, disco, VRAM, utilização e temperatura GPU por intervalos.
- Mostrar filtros de 1h, 24h, 7d e 30d em PHP/Laravel com gráficos Canvas locais.
- Calcular disponibilidade observada, sem mascarar estados desconhecidos ou confundi-la com SLA.
- Registrar episódios de alertas, atualizar última ocorrência e encerrar após nova evidência de recuperação.
- Preservar o sistema V1 e integrar uma estratégia de rollback sem destruir os dados.

## Requisitos

| Código | Descrição |
|---|---|
| RF09 | Histórico somente de dados reais |
| RF10 | Seleção de quatro períodos e médias por bucket |
| RF11 | Séries separadas de cada GPU observada |
| RF12 | Histórico de disponibilidade observada e episódios de alerta |
| RF13 | Retenção lógica de métricas por 35 dias |
| RNF08 | Banco separado sem porta de rede, volume dedicado |
| RNF09 | Imagens versionadas e rollback para a V1 |
| RNF10 | Dados ausentes permanecem nulos; nenhuma reconstrução fictícia |
| RNF11 | Sem acesso a socket Docker pela API/PHP e sem alterações no banco NOVA |

## Avaliação da V2

| Teste | Estado |
|---|---|
| Oito testes do coletor V1 | Aprovados localmente |
| Três testes de gráfico (vazio, lacuna, linha) | Aprovados localmente |
| Sintaxe de Bash e JavaScript, manifestos JSON/XML/YAML | Aprovados localmente |
| Compilação parcial das classes de domínio/repositório Java com anotações auxiliares | Aprovada localmente |
| JUnit com H2 real (deduplicação, médias, alertas, retenção e persistência) | Incluído; a executar no build Docker |
| Compilação Laravel e integração V2 | Pendente no servidor |
| Persistência após recriação/reinício da API | Teste proposto no README, pendente |

## Limitações e etapas futuras

As amostras são discretas. As médias não representam picos máximos; as lacunas não comprovam inatividade. O H2 é embarcado em uma única instância Java, sem alta disponibilidade ou backups próprios nesta versão. A aplicação permanece somente leitura e local, sem login ou TLS próprio. V3 introduzirá autenticação, permissões, auditoria e consumo por usuário; V4 administração controlada de serviços e backups.

## Demonstração

1. Explicar a arquitetura V1 e o snapshot real.
2. Mostrar as métricas atuais e o histórico preenchido desde a implantação V2.
3. Comparar os quatro períodos, estados de serviços e episódios de alertas.
4. Expor a lógica JDBC e deduplicação em Java, o controlador PHP e os scripts de instalação/teste.
5. Apresentar a evidência dos testes reais concluídos após instalação e reconhecer limitações.
