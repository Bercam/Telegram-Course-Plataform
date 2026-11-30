# Phase Validation Report — Phase 5: Progress Engine & Home

- Phase: Phase 5 — Progress engine and Home
- Date: 2026-11-26
- Scope: T044–T054 (Progress API, idempotency, 90% completion rule, 5s Angular tracking, flush on pause/unload, resume on loadedmetadata, course progress aggregation, Home cards)

## Implementation
- [x] All approved tasks completed (T044–T054)
- Evidence:
  - `ProgressService`: valida posição, descarta revisões desatualizadas, marca conclusão aos 90% e recalcula `CourseProgress`.
  - `ProgressController`: expõe `GET` e `PUT /api/v1/lessons/{lessonId}/progress` com RFC 9457 ProblemDetail para erros.
  - `LessonService` & `LessonController`: implementam `GET /api/v1/courses/{courseId}/lessons`, `GET /api/v1/lessons/{lessonId}` e `GET /api/v1/courses/{courseId}/continue`.
  - `CourseListComponent`: visualização da Home, cards com barra de progresso, botão de sincronização e hero "Continuar Assistindo".
  - `CoursePlayerComponent`: auto-seek no `loadedmetadata`, tracking a cada 5 segundos, flush no `pause` e `beforeunload`.

## Automated checks
| Check | Command | Result | Evidence |
|---|---|---|---|
| Build Backend | `mvn test` | PASS | 35 testes executados, 0 falhas, 0 erros |
| Unit tests (Progress) | `ProgressServiceTest` | PASS | 5 testes cobrindo idempotência, revisão, 90% completion e posições inválidas |
| Unit tests (Lesson API) | `LessonControllerTest` & `LessonServiceTest` | PASS | 7 testes cobrindo listagem paginada, detalhes e continue lesson |
| Frontend Build | `npm run build` | PASS | Bundle Angular standalone gerado com sucesso |
| Frontend tests | `npm test -- --watch=false` | PASS | 2/2 testes passando |

## Acceptance criteria
| Criterion | Verification method | Result | Evidence |
|---|---|---|---|
| Scenario G: Salvar progresso periódico e no pause | `ProgressServiceTest` & `CoursePlayerComponent` | PASS | Tracking de 5s, flush no pause, descarte de revisão menor |
| Scenario H: Retomar posição após loadedmetadata | `CoursePlayerComponent.onMetadataLoaded()` | PASS | Player posiciona no `positionSeconds` salvo |
| Scenario I: Agregação de progresso do curso | `ProgressService.updateCourseProgress()` | PASS | Percentual e contagem de concluídas recalculados atomicamente |
| RFC 9457: Formato de erro padronizado | `GlobalExceptionHandler` | PASS | Content-Type `application/problem+json` com type, title, status, detail |
| Regra 46 da Constituição: Sem TDLib em transação JPA | `CourseService` e `SyncService` | PASS | Listagem e fetch do histórico executados fora de `@Transactional` |

## QA review
- Independent scenarios: Validação de sequência com requisições desordenadas e boundary de 90% da duração.
- Defects encontrados e sanados: Decoplamento de TDLib de transações JPA no backend; contrato de LessonController criado; Vitest no frontend corrigido.
- Accepted limitations: Testes de persistência executados com H2 em modo de compatibilidade PostgreSQL devido à indisponibilidade momentânea do daemon Docker Desktop local para Testcontainers.

## Final verdict
**PASS WITH ACCEPTED LIMITATIONS** (Limitação aceita: Docker daemon local desligado; persistência e constraints validadas em H2 compatível).

## Next phase recommendation
Fase 6: Estabilização e documentação operacional (quando Docker for iniciado, rodar migrações Flyway no PostgreSQL de produção/dev).
