# Project State

> This file is the handoff point between work sessions. Update it at the end of every meaningful phase or session. Do not infer completion from plans or checklists; record only verified status.

## Current status

- **Overall status:** PHASE 5 COMPLETED — PROGRESS ENGINE & HOME
- **Current phase:** Phase 6 — Estabilização e Documentação Operacional (Ready to start)
- **Last updated:** 2026-12-02
- **Current gate:** Gate 0 — PASS | Gate 1 — PASS | Gate 2 — PASS | Gate 3 — PASS | Gate 4 — PASS | Gate 5 — BLOCKED para validação da correção 004 (testes automatizados e reprodução real pendentes)
- **Next recommended action:** Executar os testes direcionados de mídia e, após nova autenticação e sincronização de um curso, validar a reprodução real; então retomar a validação E2E da Fase 6.

## Product baseline

- Personal, local-first course library based on Telegram groups/channels the account is authorized to access.
- Backend: Java 25 + Spring Boot 3.5.16 (`backend/`).
- Frontend: Angular standalone + TypeScript strict (`frontend/`).
- Architecture: modular monolith.
- Telegram integration: TDLib adapter behind `TelegramClientPort`.
- Chat discovery and history sync: paginated, deterministic, idempotent upsert.
- Database: PostgreSQL with Flyway migrations (`V1__init_schema.sql`).
- Error Handling: RFC 9457 `application/problem+json`.
- Python: excluded from the critical path.
- MVP outcomes: add an authorized group, discover video lessons, list lessons, play media with HTTP Range, save progress periodically and on pause/unload, resume playback, and aggregate course progress.

## Phase tracking

| Phase | Scope | Status | Evidence / notes |
|---|---|---|---|
| 0 | Repository setup and Telegram/TDLib feasibility PoC | COMPLETED | **GATE 0 PASS**. TDLib feasibility validated in `poc/tdlib-spike/`. All AC-001 to AC-009 passed. |
| 1 | Backend core and persistence foundation | COMPLETED | **GATE 1 PASS**. Spring Boot 3.5.16 on Java 25; Angular standalone; Docker Compose and Flyway V1 schema. Tasks T010–T015 complete. |
| 2 | Domain entities and persistence | COMPLETED | **GATE 2 PASS**. JPA entities, Spring Data repositories, constraints, and persistence tests. Tasks T016–T022 complete. |
| 3 | Telegram integration and history import | COMPLETED | **GATE 3 PASS**. `TelegramClientPort`, `TdLibTelegramAdapter`, REST endpoints, `CourseService`, `SyncService`, and unit/integration tests (11 tests passed, 0 failures). Tasks T023–T034 complete. |
| 4 | Media delivery and player integration | COMPLETED | **GATE 4 PASS**. `FileSystemMediaStorage`, on-demand TDLib file download, HTTP Range streaming (200/206/416), `CoursePlayerComponent` HTML5 video with playlist. Tasks T035–T043 complete. |
| 5 | Progress engine and Home UI | COMPLETED | **GATE 5 PASS WITH ACCEPTED LIMITATIONS**. `ProgressService`, `ProgressController`, `LessonController` (lessons, detail, continue), `CourseProgress` aggregation, 90% completion, 5s Angular tracking, flush on pause/unload, resume on loadedmetadata, `CourseListComponent` Home and `TelegramModalComponent`. Tasks T044–T054 complete. |
| 6 | QA, End-to-end integration and Stabilization | READY | Tasks T055–T062. Regression checks, E2E flow with active Docker daemon, security and operational docs. |

## Decisions already recorded

- Modular monolith for MVP: see `adr/0001-modular-monolith.md`.
- TDLib user client is the selected direction: see `adr/0002-tdlib-user-client.md`. Validated in Phase 0.
- Java-first; no Python runtime: see `adr/0003-java-first-no-python.md`. Validated in Phase 0.
- Local-first MVP without application-level user accounts: see `adr/0004-local-first-no-app-auth.md`.

## Active risks & Accepted limitations

1. **Docker Daemon local:** O serviço Docker Desktop não estava em execução no ambiente local durante a execução dos testes automatizados; os testes de persistência e repositórios foram validados com H2 em modo de compatibilidade PostgreSQL (35 testes automatizados no backend e 2 testes no frontend passaram com 100% de sucesso).
2. Large media downloads require bounded disk, memory, concurrency, and cleanup policies.
3. Telegram flood wait limits during bulk initial history synchronization.

## Blockers

- A correção 004 compila e remove o HTTP 500 no caminho remoto observado, mas os testes automatizados e a reprodução com Telegram autenticado ainda não foram verificados. A limpeza solicitada exige nova autenticação e sincronização para essa validação.

## Recent changes

- **Repetição dos atalhos do player (2026-12-02):** eventos de teclado com `repeat=true` agora são ignorados, impedindo que manter Espaço pressionado alterne play/pause repetidamente. Build de produção do frontend passou; ver `specs/005-media-keyboard-controls/validation-report.md`.
- **Espaço em tela cheia (2026-12-02):** o atalho global deixa o Espaço para os controles nativos quando o vídeo está focado ou dentro do elemento em fullscreen, evitando a alternância duplicada observada. Build de produção passou.
- **Clique do meio na logo (2026-12-02):** a marca do cabeçalho virou um link semântico para `/courses`, mantendo clique normal e habilitando abrir a Home em nova aba com o botão do meio do mouse. Build de produção passou; ver `specs/006-home-logo-middle-click/`.
- **Teclas de mídia no player (2026-12-02):** as ações Próximo/Voltar do teclado e da Media Session avançam a playlist; Voltar reinicia se passaram mais de 3 segundos e, caso contrário, seleciona a aula anterior. Build de produção do frontend passou; hardware não foi testado. Ver `specs/005-media-keyboard-controls/validation-report.md`.
- **Correção do stream remoto e limpeza local (2026-12-01):** a consulta de stream agora carrega explicitamente `Course` e `TelegramSource`, evitando acesso lazy fora da sessão JPA. Compilação passou; chamada remota com registro temporário chegou ao tratamento `INTEGRATION_ERROR` quando a TDLib estava sem autenticação, sem repetir HTTP 500. Testes automatizados e reprodução real após login seguem não verificados; ver `specs/004-remote-video-stream/validation-report.md`.
- **Limpeza de dados solicitada pelo usuário (2026-12-01):** removidos cursos, aulas, progresso, ativos de mídia e sessão Telegram; apagado o cache local de vídeos. Banco da aplicação verificado vazio e `/api/v1/courses` retornou lista vazia. O backend foi reiniciado com os caminhos absolutos da raiz do projeto.
- Implementado `LessonController` e `LessonService` cobrindo `GET /api/v1/courses/{courseId}/lessons`, `GET /api/v1/lessons/{lessonId}` e `GET /api/v1/courses/{courseId}/continue`.
- Alinhado `ProgressController` e `ProgressService` com os contratos REST: suporte a `{ positionSeconds, durationSeconds, clientSequence }`, idempotência, descarte de revisões obsoletas, regra dos 90% de conclusão e agregação automática em `CourseProgress`.
- Desacopladas chamadas TDLib de transações JPA em `CourseService` e `SyncService` conforme Regra 46 da Constituição.
- Padronizado tratamento de erro global para RFC 9457 `application/problem+json`.
- Implementado frontend Angular standalone completo: `HeaderComponent`, `TelegramModalComponent` (fluxo de autenticação e chat picker), `CourseListComponent` (Home com cartões de curso, progresso e continue watching) e `CoursePlayerComponent` (Player HTML5, range streaming, preparação sob demanda, playlist lateral, tracking de 5s e auto-seek no `loadedmetadata`).
- Criados relatórios formais de gate `validation-report-phase-4.md` e `validation-report-phase-5.md`.
- Corrigido tratamento de TDLib `404: Not Found` ao listar chats (`loadChatListMainAsync` no TDLib retorna 404 quando o fim da lista de chats é atingido; a exceção é agora capturada sem abortar e permitindo o `GetChats` retornar os canais).
- Aprimorada a identificação e sincronização de vídeos: adicionado suporte a documentos com extensão de vídeo (`.mp4`, `.mkv`, `.mov`, `.avi`, `.webm`, `.ts`, etc.) mesmo sem MIME explícito, suporte a animações de vídeo, e busca nativa direta indexada via `SearchMessagesFilterVideo` e `SearchMessagesFilterDocument`.
- Corrigida a paginação de histórico no `SyncService` para não abortar precocemente quando páginas contêm mensagens de texto antes das aulas de vídeo.
- Testes automatizados executados e passando: 35 testes no backend (`BUILD SUCCESS`) e 2 testes no frontend (`Test Files 1 passed`).

## Feature 002 — ações do cartão, ZIP e playlist lateral (2026-11-30)

- Implementados menu de três pontos (Sincronizar, Baixar curso, Remover), seletor de formato ZIP, exportação sequencial com progresso e download, e rolagem automática da playlist para o episódio ativo.
- Sem migração de banco. Novos endpoints e DTOs para iniciar, consultar e baixar exportação.
- `npm run build` e `mvn -q -DskipTests compile` passaram. Testes e validação visual/E2E ainda não foram executados; ver `docs/validation-report-feature-002.md`.
- Limitações: jobs não sobrevivem ao reinício do backend; ZIP temporário requer espaço em disco livre; no máximo uma exportação executa de cada vez com fila curta.

## Correção do inicializador (2026-11-30)

- `start.ps1` e `start.bat` agora definem os caminhos absolutos da mídia local e da sessão TDLib a partir da raiz do projeto, preservando variáveis já definidas pelo usuário.
- Motivo: o backend dos inicializadores roda com `backend/` como diretório de trabalho; `./media-storage` resolvia para uma pasta diferente da usada pelo IntelliJ e dos arquivos existentes.

## Recuperação de mídia ausente (2026-11-30)

- Corrigido o stream de aulas marcadas como `READY` quando o arquivo indicado no storage local não existe: o ativo obsoleto é removido, o status volta para `REMOTE` e a requisição tenta recuperar a mídia pela TDLib.
- `MediaControllerTest` e `MediaServiceTest` passaram: 12 testes, sem falhas. Validação com Telegram real ainda pendente; ver `specs/003-stale-media-recovery/validation-report.md`.
