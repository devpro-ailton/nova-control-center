# NOVA Control Center V5.0 — Projeto prático UNIBF

Evolução da V4.0: governança de consumo, central de alertas configuráveis com
incidentes persistentes e registros internos de acompanhamento. Mantém
Java 21/Spring Boot, PHP 8.4/Laravel e a integração com NOVA somente leitura.
O módulo é exclusivo de administradores.

## Instalação Ubuntu

Requer V4.0 live, o diretório original e Docker Compose v2.

```bash
cd ~/Downloads
unzip NOVA_Control_Center_V5.zip
cd NOVA_Control_Center_V5
chmod +x scripts/*.sh
./scripts/upgrade-v5.sh "$HOME/Downloads/NOVA_Control_Center_V4"
./scripts/status.sh
./scripts/smoke-v5.sh
```

Senha sudo = usuário Linux; senha administrador = existente no Control Center.
Não realize operações Docker do painel durante a atualização.
O build ocorre com a V4 ativa. Só são recriados os containers API e Web do
Control Center. Os coletores, executor, volume H2 e contas atuais são preservados.
As imagens V4 voltam automaticamente se o smoke falhar após a troca.
Não há instalação/migração no PostgreSQL.

Acesse http://localhost:8095/governance pelo túnel SSH.

## Central de alertas

Java avalia os snapshots a cada 30 segundos. Os limiares iniciais são
CPU 90%, RAM 90%, disco raiz 85%, temperatura de GPU 80 °C, VRAM 90%,
beta diário 80% de limite configurado e tokens mensais 80% de limite configurado.
São avisos operacionais escolhidos como ponto de partida, não limites físicos
seguros ou políticas de autorização. Podem ser alterados pelo ADMIN.

Os incidentes são abertos enquanto um sinal for observado, sem duplicar o mesmo
código ativo. O administrador pode reconhecer; reconhecimento não encerra.
O encerramento acontece quando uma amostra avaliada deixa de apresentar o sinal.
Ausência de medidas não encerra seus incidentes de hardware. Alarmes de coleta
registram indisponibilidade; o banco local retém incidentes encerrados por 90 dias,
mostra até os 200 mais recentes, com abertos primeiro. A tela reflete a última
avaliação após atualizar a página. Não envia e-mail/WhatsApp nem executa ações
automáticas ou escalonamento.

## Consumo e acompanhamento

As agregações são dos até 500 clientes mais recentes da amostra V3.2, não do
universo completo. Agrupa por código de plano observado; códigos podem estar
abreviados/ambíguos. Contagem beta diária só é comparada ao limite de planos com
código exato beta. Tokens de entrada/saída conhecidos não negativos são somados
com BigInteger; podem estar incompletos. Limites nulos ou não positivos não são
avaliados. Plano associado marcado inativo é um sinal de triagem, não prova de
autorização. Uma assinatura dentro do intervalo por datas não necessariamente
está autorizada. Não calcula saldo ou cobrança. Ausência de sinais numa amostra
não comprova que todos os clientes estejam abaixo dos limites. Snapshot
desatualizado não é usado como consumo atual.

O ADMIN consegue registrar notas de até 500 caracteres em plano ou cliente
selecionado de amostra recente. Referência abreviada só é aceita quando
inequívoca na amostra; o registro guarda o horário da amostra, plano observado,
autor e horário. Não é um identificador permanente. Se a amostra mudar antes
do envio, o formulário precisa ser atualizado. Nenhum nome de cliente é
persistido no banco de acompanhamento; não insira dados pessoais, segredos ou
credenciais no campo de observação. Mostra até 200 notas mais recentes.
As notas são mantidas no banco local até rotina de retenção definida no futuro.

## Dados e segurança

Um banco local separado `/app/history/ncc-governance.mv.db` usa o volume existente
`nova-control-center_history_data`. Configurações com revisão otimista, incidentes
e notas registram o administrador responsável. Os bancos locais de histórico e
autenticação não são modificados pela nova funcionalidade. Os coletores
PostgreSQL/host e executor Docker da V4 não são alterados. As consultas de clientes
são as mesmas da V3.2. Sem senha PostgreSQL dentro de Java/PHP; sem operações
de escrita no banco de produção, mudança de plano, cobrança ou alteração de cota.

## Rollback

```bash
./scripts/rollback-v4.sh "$HOME/Downloads/NOVA_Control_Center_V4"
```

Preserva o novo banco de governança para futura atualização e mantém executor
e demais serviços. Não execute docker compose down -v.
