# Plan 001 — Biblioteca de cursos Telegram e retomada

- **Status:** Ratificado e Implementado
- **Spec:** [spec.md](./spec.md)

## 1. Abordagem

Implementar como fatia vertical em monólito modular. A primeira entrega técnica é um spike isolado da TDLib. Após sua validação, implementar os módulos Telegram, Course, Lesson, Media e Progress.

## 2. Componentes afetados

Backend:
- `telegram`: auth, chats, history, file download.
- `course`: CRUD local e catálogo.
- `lesson`: importação e ordenação.
- `sync`: jobs e cursores.
- `media`: storage e stream.
- `progress`: persistência e retomada.

Frontend:
- `home`
- `telegram-connection`
- `course-library`
- `course-detail`
- `lesson-player`
- `progress`

## 3. Persistência

Tabelas:
- `telegram_source`
- `course`
- `lesson`
- `media_asset`
- `lesson_progress`
- `course_progress` (projeção opcional; preferir cálculo até haver necessidade)

Constraints:
- `telegram_source.chat_id` unique.
- `course.telegram_source_id` unique.
- `(course_id, telegram_message_id)` unique.
- `lesson_progress.lesson_id` unique no MVP.

## 4. Integração

Criar `TelegramClient` como porta. `TdLibTelegramClient` implementa a integração nativa. A camada application não importa classes geradas pela TDLib.

A API HTTP não deve aguardar operações longas. Autenticação e sincronização retornam estados assíncronos consultáveis.

## 5. Sincronização

- Persistir estado e cursor.
- Importar histórico em páginas.
- Processar e persistir cada página em transação curta.
- Usar upsert/constraint para idempotência.
- Não marcar conclusão antes de confirmar persistência.
- Retry apenas para erros transitórios.
- Limitar jobs simultâneos.

## 6. Mídia

- Armazenamento local configurável.
- Download sob demanda.
- Arquivo temporário seguido de rename atômico.
- `MediaStorage` abstrai filesystem.
- Endpoint de stream com suporte a Range.
- Não iniciar player até mídia estar pronta.

## 7. Progresso

- Snapshot a cada 5 segundos.
- Flush em pause e troca de aula.
- `sendBeacon`/`pagehide` como best effort.
- API idempotente.
- Sequência por sessão/aba para descartar requisições atrasadas.
- Posição validada pelo servidor.
- Conclusão a 90%.

## 8. Segurança

- Sem auth da aplicação no MVP.
- Bind `127.0.0.1`.
- CORS restrito.
- Segredos e sessão fora do Git.
- Diretório TDLib protegido.
- Nenhuma tentativa de contornar restrições Telegram.

## 9. Estratégia de testes

- Unitários: mapper de mensagem, título fallback, ordenação, regra de conclusão, resolução continue.
- Integração: repositórios, constraints, transações, sincronização idempotente com PostgreSQL Testcontainers.
- Contrato: validação dos DTOs e status HTTP.
- Mídia: Range, 206, 416, arquivo incompleto e desconexão.
- Frontend: estados de loading/error/empty, player events e cleanup.
- E2E: conectar (com ambiente de teste), adicionar chat, abrir curso, reproduzir fixture de vídeo e retomar.

## 10. Riscos

| Risco | Mitigação |
|---|---|
| Build JNI difícil | Spike e alternativa TDLib JSON interface |
| Mudança de IDs de arquivo | Tratar file ID como referência operacional e reconciliar |
| Histórico grande | Paginação, cursor e limite de concorrência |
| Formato não suportado | Exibir erro; não transcodificar no MVP |
| Rede instável | Estado persistido e retry com backoff |
| Progresso concorrente | Sequência/revision e testes multi-aba |
| Exposição local | Bind loopback e sem port-forwarding |

## 11. Critério de conclusão

Todos os cenários A–I da spec passam; build, testes e documentação estão atualizados; spike TDLib aprovado; nenhum segredo no repositório.
