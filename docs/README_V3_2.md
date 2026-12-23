# NOVA Control Center 3.2 — Projeto prático UNIBF

Atualização da V3.1 instalada e validada. Java 21/Spring Boot controla autenticação, API
e histórico H2. PHP 8.4/Laravel apresenta os painéis. Um coletor local Python/systemd
lê dados administrativos do PostgreSQL da NOVA em uma transação READ ONLY.

## Instalação (NOVA, Ubuntu)
Requer V3.1 live, Docker Compose v2, sudo, Python 3 e PostgreSQL da NOVA no container
`nova-postgres` (banco `nova`, schema `nova_auth`).
Não precisa escolher uma nova senha.

```bash
cd ~/Downloads
unzip NOVA_Control_Center_V3_2.zip
cd NOVA_Control_Center_V3_2
chmod +x scripts/*.sh
./scripts/upgrade-v32.sh "$HOME/Downloads/NOVA_Control_Center_V3_1"
./scripts/status.sh
./scripts/smoke-v32.sh
```

O script valida o administrador da V3.1, constrói e testa as imagens novas enquanto
V3.1 está ativa, pré-valida SQL de produção em somente leitura, e só então troca
os dois containers do Control Center. Em caso de falha após a troca, tenta
restaurar V3.1 sem apagar volumes. Mantém .env, volume H2, contas e senha existentes.
Não publica portas adicionais. O frontend permanece em 127.0.0.1:8095.
Acesse /nova como administrador, por meio do túnel SSH existente.

## Clientes NOVA

- Total de cadastros, planos ativos e consumo observado; até os 500 clientes mais recentes.
- Última assinatura dentro do intervalo de datas, com status bruto e plano associado.
- Limites definidos no plano, permissões (até 100 por plano), preço e armazenamento.
- Registros beta do dia local, requisições distintas por request_id e tokens registrados.
- Até 100 planos e 20 canais/modelos; totais do banco não dependem dos limites de exibição.
- Períodos locais America/Porto_Velho, mês civil corrente; horários da coleta em UTC.
- Nenhum saldo de cotas, autorização efetiva ou cobrança é inferido.
- Tokens nulos/negativos não são somados; somas podem estar incompletas.
- Somente ADMIN (não OPERATOR/VIEWER). A busca filtra apenas a amostra disponível.

O coletor roda a cada 90 s e usa SQL estático no host, sem senha de PostgreSQL nos
containers Java/PHP, sem Docker socket montado nos aplicativos. O coletor host
tem acesso privilegiado ao Docker; a proteção depende também da integridade do
host e de seus arquivos root-owned. Não há DDL, mudanças de clientes ou permissões.
O snapshot é root:10001, modo 0640, diretório 0750; montado somente leitura no Java.
Apenas nomes de exibição e referências abreviadas são apresentados, sem acessar
as colunas de e-mail, hash, token, identidades e auditoria. Nomes de exibição são dados
privados e podem conter informações inseridas por usuários; não compartilhe a captura
com dados reais. Amostras inválidas não sobrescrevem a última válida; amostras acima
de 240 s são rotuladas STALE. A página não altera o banco.

## Rollback manual

```bash
./scripts/rollback-v31.sh "$HOME/Downloads/NOVA_Control_Center_V3_1"
```

Desativa só o novo coletor administrativo e volta às imagens V3.1. Não remove
o volume H2, o snapshot, os containers da NOVA ou seus dados. Não execute
`docker compose down -v`.

## Diagnóstico

```bash
sudo systemctl status nova-control-center-nova-ro.timer --no-pager
sudo journalctl -u nova-control-center-nova-ro.service -n 20 --no-pager
./scripts/status.sh
```

O coletor não imprime os valores do snapshot nem a saída de erro do SQL.
Não envie snapshots, .env, bancos H2, credenciais ou capturas com dados de clientes ao suporte.
Se a coleta não for validada, V3.1 permanece ativa; envie apenas mensagens de estado.
