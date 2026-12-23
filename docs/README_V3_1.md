# NOVA Control Center — V3.1

**Projeto prático de pós-graduação em Java e PHP — UNIBF**  
Autor: Ailton Pantoja de Souza

V3.1 adiciona autenticação e administração de contas **locais do Control Center**. Não integra usuários, planos ou quotas da NOVA nesta etapa. O histórico e o coletor V2 permanecem.

## Atualizar a V2 em funcionamento

Mantenha a V2 original e suas imagens para rollback. Não extraia por cima da pasta V2.

```bash
cd ~/Downloads
unzip NOVA_Control_Center_V3_1.zip
cd NOVA_Control_Center_V3_1
chmod +x scripts/*.sh
./scripts/upgrade-v3.sh "$HOME/Downloads/NOVA_Control_Center_V2"
```

O script confere a V2, executa seus testes, copia a configuração (.env privado), constrói as imagens 3.1.0 sem parar a V2, preserva o volume existente e solicita a senha do administrador no terminal (oculta). Escolha uma senha forte de pelo menos 12 caracteres e no máximo 72 bytes UTF-8. Não envie a senha ao chat. O primeiro usuário se chama **admin** e não existe senha padrão. Se uma tentativa anterior já criou a conta V3, utilize a senha escolhida anteriormente.

O bootstrap cria uma credencial temporária em arquivo restrito em /var/lib/nova-control-center-auth-bootstrap, montado somente na API Java, e apaga o arquivo ao final (ou no cleanup em caso de falha). Se o processo for interrompido à força, verifique e remova o arquivo residual depois de confirmar que a conta já foi criada:

```bash
sudo ls -l /var/lib/nova-control-center-auth-bootstrap/
sudo rm -f /var/lib/nova-control-center-auth-bootstrap/admin-password
```

Não imprima o conteúdo. Não remova o diretório, pois é um bind mount. Após criar a conta, a API não depende mais do arquivo.

A troca recria apenas as aplicações do Control Center e pode causar breve interrupção do painel. O PostgreSQL, n8n, Ollama e demais containers NOVA não são alterados. O script executa testes de login Java e PHP, acesso aos dados preservados e logout. Se falhar, tenta restaurar a V2 automaticamente.

## Acesso

Use o mesmo túnel SSH e a mesma porta da V2. Abra http://localhost:8095 e entre como **admin** com a senha definida por você. A página /login antecede o dashboard. O painel continua vinculado a 127.0.0.1 e deve ser usado por túnel SSH/Tailscale; **não publique na internet**.

Para conferir novamente (a senha é solicitada de forma oculta):

```bash
./scripts/status.sh
./scripts/smoke-v3.sh
sudo docker ps
```

Esperado: API UP, endpoints protegidos, login PHP/CSRF OK, sessão PHP autenticada, histórico autorizado/preservado, administração autorizada, auditoria OK, logout/revogação OK, SMOKE V3.1 OK.

## Perfis

| Perfil | Monitoramento e histórico | Auditoria de contas | Administrar contas |
| --- | --- | --- | --- |
| Visualizador (VIEWER) | Sim | Não | Não |
| Operador (OPERATOR) | Sim | Sim | Não |
| Administrador (ADMIN) | Sim | Sim | Sim |

Todos podem alterar a própria senha. Contas criadas ou redefinidas pelo administrador precisam trocar a senha temporária no primeiro acesso; até lá, o Java autoriza somente identificação, troca de senha e logout. O administrador pode criar contas, mudar papel/ativar-desativar e redefinir senhas de outras contas. A própria conta não pode ser desabilitada/rebaixada e o último administrador ativo é protegido.

## Arquitetura e segurança

- API Java Spring Security exige token Bearer opaco e autoriza as rotas pelo papel. O endpoint de healthcheck e o de login são as exceções; a API não tem porta publicada.
- Senhas com BCrypt (custo 12); hashes SHA-256 dos tokens; tokens aleatórios de 256 bits, validade máxima 8 horas e aproximadamente 30 minutos de inatividade. Logout, alteração de senha e mudanças administrativas revogam sessões correspondentes.
- Limitação de tentativas: 8 por usuário e 40 no total, por janela de 5 minutos, na instância Java. Limitador é local em memória e reinicia junto com a API.
- Laravel mantém o token na sessão do servidor, regenera o ID após login, invalida a sessão no logout, CSRF nos formulários, cookie HttpOnly/SameSite Strict, sessão em arquivo criptografada pelo Laravel.
- O H2 de contas `ncc-auth.mv.db` é separado do H2 histórico `ncc.mv.db`, dentro do volume dedicado do Control Center. Não é o banco `nova_auth`. Arquivos H2 não são criptografados em repouso; proteja o host/volume.
- Auditoria de login aceito/negado, logout, criação/alteração, redefinição e troca de senha; última janela disponível de até 100 registros, retenção lógica de 90 dias. Não é uma trilha inviolável ou uma auditoria geral de todos os requests.
- O navegador não recebe o token da API; comunicação PHP -> Java na rede interna do Compose. O TLS do navegador não é configurado nesta versão porque o uso é loopback dentro do túnel SSH. Não altere o bind para 0.0.0.0.
- Sem leitura/escrita na NOVA, sem acesso a docker.sock, sem operações administrativas nos serviços ou dados dos clientes.

## Rollback manual

Se a V3.1 falhar, o script tenta a V2 automaticamente. Em caso de necessidade:

```bash
./scripts/rollback-v2.sh "$HOME/Downloads/NOVA_Control_Center_V2"
```

Isso mantém os arquivos H2. A V2 **não possui login próprio**, embora continue local; não use rollback para exposição pública. Não execute down -v/volume prune.

## Validação e TCC

A V1 e a V2 foram confirmadas pelo autor em 22/12/2026: smoke V2 OK, dashboard histórico real com seis amostras, containers NOVA preservados.

O pacote V3.1 foi validado localmente com testes do coletor (8), gráficos (3), compilação Java parcial e verificações de sintaxe/configuração/segurança. O build no servidor executará a suíte JUnit, inclusive a integração HTTP para os três perfis e revogação de sessão, com bases de teste independentes. A validação completa da V3.1 ainda depende desse build e do smoke no servidor. Não é uma auditoria de segurança independente.

Consulte docs/PROJETO_TCC.md, docs/CONTRATO_API_V3_1.md e docs/VALIDACAO_V3_1.txt. Os documentos das versões anteriores foram preservados.

**Próxima etapa V3.2:** levantamento do schema nova_auth e integração somente leitura com usuários, planos e cotas reais, mediante revisão explícita das permissões.
