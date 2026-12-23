# NOVA Control Center V4.0 — Projeto prático UNIBF

Evolução da V3.2 instalada e validada. Adiciona operações Docker restritas ao
administrador do painel, preservando Java 21/Spring Boot, PHP 8.4/Laravel, H2,
telemetria do host e consulta somente leitura de clientes da NOVA no PostgreSQL.

## Instalação no servidor Ubuntu

Requer V3.2 live e seu diretório original, Docker Compose v2, systemd e Python 3.

```bash
cd ~/Downloads
unzip NOVA_Control_Center_V4.zip
cd NOVA_Control_Center_V4
chmod +x scripts/*.sh
./scripts/upgrade-v4.sh "$HOME/Downloads/NOVA_Control_Center_V3_2"
./scripts/status.sh
./scripts/smoke-v4.sh
```

O sudo pede a senha Linux; o administrador do Control Center usa a senha já criada.
A construção e verificação do executor não iniciam/paralisam/reiniciam os serviços
da NOVA. Troca apenas as imagens API e Web do Control Center após pré-validação.
Rollback automático ao falhar após a troca. Não remove H2, contas, histórico ou
banco PostgreSQL. Não reinstala o coletor da V3.2.

Acesse http://localhost:8095/operations pelo túnel SSH existente.

## Operações

A lista fixa inicial, tanto no Java quanto no executor host, é:

| Serviço | START | STOP | RESTART |
|---|---|---|---|
| nova-webui | Sim | Sim | Sim |
| nova-searxng | Sim | Sim | Sim |
| Todos os outros | Não | Não | Não |

START somente para CREATED/EXITED; STOP/RESTART somente para RUNNING.
Confirmação em texto exato, por exemplo REINICIAR nova-searxng. Parar ou reiniciar
interrompe o serviço; faça uma ação real somente em janela de manutenção.
O servidor nunca executa automaticamente ações baseadas em alertas ou métricas.
Não existe terminal remoto, shell arbitrário, edição de imagens, redes ou volumes.

## Arquitetura e controles

PHP valida sessão, perfil e CSRF; Java valida token e ROLE_ADMIN, alvo e confirmação,
estado observado, ausência de fila ou execução em andamento e intervalo de 120 s.
Uma fila privada contém exclusivamente um arquivo por alvo permitido; Java escreve
solicitações atomically e responde HTTP 202 (aceita, não executada). O executor Python
root-owned roda via timer de 5 s, valida novamente a lista e a idade de até 90 s,
confirma nome e ID completo do container e verifica seu estado. Executa apenas
argumentos fixos Docker; não usa shell. O cooldown é novamente aplicado no host.
A API não monta o Docker socket. Não é instalada nenhuma ferramenta de controle no
container PHP. O diretório de resultados é somente leitura para Java; histórico
do executor limitado aos últimos 100 registros. A auditoria H2 registra REQUESTED,
não resultado final; o resultado confirmado é exibido no histórico de operações.

O executor é um componente privilegiado do host; a integridade do host e do Java
é necessária. Um comprometimento da API pode forjar solicitações para os dois alvos
permitidos, mas o executor não aceita alvos/argumentos arbitrários. O arquivo da fila
é considerado não confiável: nome fixo, tamanho limitado, tipo regular, proprietário
UID 10001, rejeição de links e hardlinks, schema estrito. Pedidos já aceitos podem
ser executados mesmo se o usuário sair da sessão antes do consumo, dentro da validade.
Não exponha o serviço diretamente à internet. A proteção inclui, mas não substitui,
boa administração do host.

O marcador RUNNING é gravado antes do comando. Se interrompido, vira UNKNOWN, nunca
é repetido automaticamente. Pedidos que expiraram não são executados. Em caso de
falha, resultado incerto ou demora, verifique o estado real do serviço antes de
repetir. O resultado SUCCESS confirma retorno do Docker e estado esperado, não
saúde funcional ou sucesso de uma operação de negócio.

## Diagnóstico e rollback

```bash
sudo systemctl status nova-control-center-ops.timer --no-pager
sudo journalctl -u nova-control-center-ops.service -n 20 --no-pager
./scripts/rollback-v32.sh "$HOME/Downloads/NOVA_Control_Center_V3_2"
```

O rollback desativa apenas o novo executor e volta às imagens V3.2, sem remover
volumes. Não desfaz ações Docker já realizadas. Não execute docker compose down -v.
Em caso de necessidade, valide as operações reais primeiro em um ambiente de teste.
