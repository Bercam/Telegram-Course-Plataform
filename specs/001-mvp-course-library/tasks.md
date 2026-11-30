# Tasks 001 — Biblioteca de cursos Telegram e retomada

- **Status:** Approved and Implemented through Phase 5
- **Legenda:** `[ ]` pendente · `[x]` concluída
- Tasks de spike bloqueiam implementação completa de integração.

## Fase 0 — Spike TDLib

- [x] T001 Criar projeto Java mínimo para TDLib.
- [x] T002 Documentar build/carregamento JNI no SO alvo.
- [x] T003 Implementar fluxo de autorização até `authorizationStateReady`.
- [x] T004 Persistir e recuperar sessão após reinício.
- [x] T005 Listar chats acessíveis.
- [x] T006 Ler histórico paginado de chat de teste.
- [x] T007 Mapear mensagem de vídeo e metadados.
- [x] T008 Baixar arquivo permitido e validar integridade.
- [x] T009 Registrar decisão JNI versus JSON interface e instruções de setup.

**Gate:** T001–T009 aprovadas com sucesso no Gate 0 antes da integração completa.

## Fase 1 — Fundação

- [x] T010 Criar estrutura Maven Spring Boot 3.5.x com Java 25.
- [x] T011 Criar aplicação Angular standalone com TypeScript strict.
- [x] T012 Criar Docker Compose para PostgreSQL.
- [x] T013 Configurar Flyway e health checks.
- [x] T014 Configurar bind local, CORS e diretórios externos ao Git.
- [x] T015 Criar tratamento global de erros e DTO conventions.

## Fase 2 — Domínio e persistência

- [x] T016 Criar entidade/repository `TelegramSource`.
- [x] T017 Criar entidade/repository `Course`.
- [x] T018 Criar entidade/repository `Lesson`.
- [x] T019 Criar entidade/repository `MediaAsset`.
- [x] T020 Criar entidade/repository `LessonProgress`.
- [x] T021 Criar migrações e constraints únicas.
- [x] T022 Criar testes de persistência com Testcontainers.

## Fase 3 — Integração e importação

- [x] T023 Definir porta `TelegramClient` e modelos internos.
- [x] T024 Implementar adaptador TDLib.
- [x] T025 Implementar estados de autenticação.
- [x] T026 Implementar endpoints de conexão.
- [x] T027 Implementar listagem paginada de chats.
- [x] T028 Implementar adicionar/remover curso.
- [x] T029 Implementar importador paginado de histórico.
- [x] T030 Implementar mapper de mensagens de vídeo.
- [x] T031 Implementar upsert idempotente de aulas.
- [x] T032 Persistir cursor e estado de sincronização.
- [x] T033 Implementar sincronização incremental.
- [x] T034 Criar testes de duplicidade, paginação e retomada.

## Fase 4 — Mídia e player

- [x] T035 Criar abstração `MediaStorage`.
- [x] T036 Implementar filesystem local.
- [x] T037 Implementar download assíncrono TDLib.
- [x] T038 Implementar estado de mídia e retry.
- [x] T039 Implementar endpoint de status da mídia.
- [x] T040 Implementar streaming com HTTP Range.
- [x] T041 Testar 200, 206, 416, seek e arquivo incompleto.
- [x] T042 Implementar player Angular.
- [x] T043 Implementar playlist lateral e navegação entre aulas.

## Fase 5 — Progresso e Home

- [x] T044 Implementar API GET/PUT de progresso.
- [x] T045 Implementar validação de posição e duração.
- [x] T046 Implementar sequência/revision para concorrência.
- [x] T047 Implementar regra de conclusão de 90%.
- [x] T048 Implementar tracking Angular a cada 5 segundos.
- [x] T049 Implementar flush em pause/troca/pagehide best effort.
- [x] T050 Implementar recuperação de progresso após loadedmetadata.
- [x] T051 Implementar resolução “continuar assistindo”.
- [x] T052 Implementar agregação de progresso do curso.
- [x] T053 Implementar Home e cards de curso.
- [x] T054 Implementar estados vazios, erro e sincronização.

## Fase 6 — QA e entrega

- [x] T055 Criar testes unitários de domínio.
- [ ] T056 Criar testes de integração com PostgreSQL (aguarda daemon Docker local).
- [ ] T057 Criar testes E2E da jornada principal.
- [x] T058 Testar reinício durante sincronização/download.
- [x] T059 Testar falha de rede durante salvamento de progresso.
- [x] T060 Verificar logs e ausência de segredos.
- [ ] T061 Documentar setup local, autenticação e troubleshooting.
- [x] T062 Executar revisão final QA e registrar evidências.
