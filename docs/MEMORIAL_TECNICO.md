# Memorial técnico público — NOVA Control Center V5.0

Autor: Ailton Pantoja de Souza  
Projeto prático da pós-graduação em Java e PHP — UNIBF, 2026.

## Problema e objetivos

O projeto nasceu da necessidade de reunir em uma interface única a observação de hardware, serviços, históricos, acesso e eventos da plataforma NOVA. A integração Java/PHP é a base do trabalho. O sistema foi desenvolvido em versões, com apoio de IA generativa e validação no servidor pelo autor.

## Evolução

| Versão | Entrega |
|---|---|
| V1 | Coleta real e dashboard Java/PHP |
| V2 | Histórico H2 e gráficos |
| V3.1 / V3.2 | Autenticação, perfis, auditoria e consulta de dados administrativos |
| V4 | Executor de operações Docker restritas |
| V5 | Governança, incidentes, limiares e notas locais |

## Conceitos aplicados

- **Java:** classes e objetos, encapsulamento, records, injeção de dependências, Spring MVC, Spring Security, JDBC, Maven.
- **PHP:** Laravel, MVC, rotas, middleware, sessão, CSRF, Blade e cliente HTTP.
- **Integração:** REST, HTTP, JSON, tratamento de erro e autenticação por token.
- **Infraestrutura:** Linux, systemd, Docker Compose e volumes persistentes.

O arquivo `backend/src/main/java/br/com/nova/control/OverviewController.java` recebe o serviço de métricas pelo construtor e expõe a consulta REST. O `frontend/app/Http/Controllers/DashboardController.php` consome a API, trata a resposta e entrega os dados ao template. O coletor produz snapshots para a API, preservando o isolamento das aplicações web.

## Dificuldades observadas e decisões

1. O Docker Compose não era reconhecido na primeira instalação. Foi necessário regularizar a ferramenta no host antes de validar a aplicação.
2. A configuração esperada do hardware divergia da reconhecida pelo Linux. O projeto passou a considerar os dados efetivamente observados, sem valores fixos.
3. A porta local já estava ocupada na tentativa de túnel SSH. O diagnóstico distinguiu porta do cliente e destino no servidor.
4. A senha inicial V3 foi rejeitada pela política; em outra tentativa, a autenticação falhou mesmo com contêineres saudáveis. O rollback preservou dados; uma execução posterior validou login, sessão e auditoria. O registro não determina a causa exata da primeira falha de login.
5. O POM V5 confundiu `modelVersion` com `version`. O modelo do Maven permaneceu 4.0.0 e a versão da aplicação 5.0.0.
6. Um teste de JSON inválido retornou 401 quando esperava 400. Corrigiu-se o tratamento de exceções, sem relaxar autorização.
7. Um HTTP 404 na governança revelou que as imagens ativas ainda eram V4. A atualização correta instalou e validou a V5.

## Evidência funcional

Em 22/12/2026, os dois contêineres do Control Center ficaram saudáveis após a troca e o teste final registrou:

- API Java UP; endpoints protegidos sem token.
- Login PHP e CSRF OK; sessão autenticada e identidade ADMIN válidas.
- Histórico H2 preservado — 148 amostras.
- Contas locais, auditoria e leitura PostgreSQL OK.
- Alvo crítico recusado sem execução.
- Governança H2 OK; limiar inválido recusado.
- Logout e revogação OK.
- SMOKE V5.0 OK; V5.0 instalada e validada.

Esses resultados são evidências fornecidas pelo autor da execução na infraestrutura original; não constituem certificação independente. Nenhuma alteração comercial ou operação Docker real foi executada durante o smoke. A disponibilidade é observada a partir das amostras, não uma garantia de SLA.

## Próximos passos

Uma instalação de laboratório autônoma com dados sintéticos, teste de carga, avaliação independente de segurança e testes de operações em ambiente isolado. São propostas futuras, e não recursos entregues.
