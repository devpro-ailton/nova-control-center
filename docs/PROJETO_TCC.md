# NOVA Control Center — projeto prático UNIBF (V3.1)

**Autor:** Ailton Pantoja de Souza  
**Curso:** Pós-graduação em Java e PHP  
**Data:** 22/12/2026  
**Estado:** V1 e V2 validadas no ambiente real; V3.1 desenvolvida, testes completos pendentes.

## Evolução

V1: coleta Linux/NVIDIA/Docker/Ollama, API REST Java e dashboard PHP. Smoke test aprovado no servidor.  
V2: H2 embarcado, histórico e gráficos, deduplicação e alertas; smoke V2 OK, H2 READY e screenshot real com seis amostras em 22/12/2026.  
V3.1: autenticação de contas locais, RBAC e auditoria, antes da integração com usuários reais da NOVA.

## Requisitos V3.1

- RF14: login e logout no Control Center.
- RF15: papéis ADMIN, OPERATOR, VIEWER e autorização no backend.
- RF16: gerenciamento de contas locais exclusivamente pelo administrador.
- RF17: alteração de senha, redefinição temporária e revogação de sessões.
- RF18: registro de eventos de autenticação e administração.
- RNF12: hashes de senhas/tokens, ausência de credencial padrão e bootstrap protegido.
- RNF13: CSRF em formulários PHP, sessões com identificação regenerada e cookie HttpOnly.
- RNF14: não conectar ao banco nova_auth nem alterar serviços/contas da NOVA.
- RNF15: manter histórico V2 e rollback versionado.

## Implementação

Java/Spring Security valida tokens opacos, papéis e estado da conta para cada requisição. H2 separado armazena contas/sessões/auditoria, com transações JDBC. PHP/Laravel implementa as páginas, sessão web, controle de navegação, formulários CSRF e consumo autenticado da API. O coletor permanece inalterado. O sistema continua limitado ao ambiente local acessado por SSH.

## Validação prevista

| Teste | Estado |
|---|---|
| Coletor e gráficos das versões anteriores | 11 testes locais aprovados |
| Limitação de tentativas, regra de senha, validação de nome, SHA-256 | Verificação Java parcial aprovada |
| Compilação parcial de domínio, repositório e serviço de autenticação | Aprovada com dependências auxiliares simuladas |
| API sem token deve negar acesso; papel insuficiente retorna 403 | Teste JUnit HTTP incluído, a executar no build |
| Criação de conta e troca obrigatória da senha temporária | Teste de integração incluído |
| Sessão revogada após logout/alteração de conta | Testes de integração incluídos |
| Login PHP, CSRF, conta admin e histórico real preservado | Smoke V3.1 a executar no servidor |

Não são relatados resultados de segurança ou implantação V3.1 ainda inexistentes. A documentação anterior registra resultados reais da V1/V2.

## Limitações

Sem MFA, auditoria independente, criptografia H2 em repouso, TLS próprio ou mecanismo de recuperação automática da senha de administrador. O limite de tentativas é local em memória, a auditoria não é inviolável. Sem integração nova_auth, faturamento, planos/quotas, gestão de serviços ou backups. V3.2 deverá estudar a base NOVA e preparar um perfil de consulta somente leitura; V4 incluirá operações administrativas autorizadas.

## Referências técnicas

- Spring Security, armazenamento de senhas: https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html
- Spring Security, autorização HTTP: https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html
- Laravel Sessions: https://laravel.com/docs/13.x/session
- Laravel Authentication: https://laravel.com/docs/13.x/authentication

## Evolução V3.2 — administração de clientes NOVA

O projeto separa as contas locais do painel (H2/Spring Security) do cadastro
de clientes da IA (PostgreSQL). A integração utiliza o padrão coletor/snapshot/API
REST/view Blade, com fronteira explícita entre acesso administrativo e operação
da IA. A visualização é somente leitura, limitada ao perfil ADMIN. A evidência de
validação prática será o resultado SMOKE V3.2 OK no servidor, após instalação.
O módulo não implementa edição de assinaturas, cobrança financeira ou autorização
de uso da NOVA.

## Evolução V4.0 — operações restritas de infraestrutura

Inclui interface Laravel, autenticação Spring Security e fila de ações assíncronas,
com validação de regras no Java e no executor Python/systemd privilegiado, sem
socket Docker nos containers da aplicação. Usa lista restrita a dois serviços,
confirmação textual, limite de frequência e auditoria de solicitação/resultado.
A troca dos containers do Control Center preserva as funcionalidades V1–V3.2.
Validação sem interrupção da NOVA no smoke de instalação; a execução real de uma
operação autorizada deve ser demonstrada em ambiente de teste ou manutenção.

## Evolução V5.0 — governança, alertas e acompanhamento

A V5 adiciona um mecanismo de avaliação agendada em Java com persistência H2,
deduplicação de incidentes e reconhecimento por administrador, configuração
versionada de limiares e comparação dos registros observados de consumo
contra limites configurados nos planos da NOVA. O frontend PHP utiliza REST
e formulários CSRF, com visualização de incidentes, consumo e registro de notas
internas. A arquitetura mantém a fronteira de somente leitura do PostgreSQL,
sem alterar autorização de clientes ou serviços. Evidência prática: smoke V5,
teste funcional manual de configurar limiar seguro e registrar uma nota
não sensível de demonstração no banco H2, screenshots anonimizadas.
