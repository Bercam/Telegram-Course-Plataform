# Roadmap do MVP

## Princípio

Entregar fatias verticais utilizáveis. A prova de conceito TDLib é o primeiro risco a validar. Não construir UI completa antes de confirmar autenticação, listagem de chats, histórico e acesso a mídia.

## Fase 0 — Spike TDLib

**Objetivo:** provar integração Java/JNI no ambiente alvo.

- Build/carregamento da TDLib.
- Autenticação de conta de teste.
- Persistência de sessão.
- Listagem de chats.
- Histórico paginado.
- Identificação de vídeo.
- Download de vídeo permitido.

**Saída:** relatório do spike, instruções reproduzíveis e decisão JNI versus JSON interface.

## Fase 1 — Fundação

- Repositório backend e frontend.
- Docker Compose PostgreSQL.
- Flyway.
- Health check.
- Configuração local.
- Modelo inicial de curso/origem/aula.

**Saída:** aplicação sobe localmente e persiste dados.

## Fase 2 — Conexão e biblioteca Telegram

- Máquina de estados de autorização.
- Conectar conta.
- Listar chats.
- Adicionar chat como curso.
- Remover curso localmente.

**Saída:** usuário consegue selecionar grupos/canais e vê-los na biblioteca.

## Fase 3 — Importação e catálogo

- Importação paginada.
- Mapeamento de mensagens com vídeo.
- Upsert idempotente.
- Estado/cursor persistidos.
- Sincronização incremental.
- Listagem de aulas.

**Saída:** curso apresenta aulas ordenadas sem duplicidade.

## Fase 4 — Mídia e player

- Download sob demanda.
- Storage local.
- Estados de mídia.
- Streaming HTTP Range.
- Player HTML5.
- Playlist lateral.

**Saída:** vídeo reproduz, pausa e permite seek no browser.

## Fase 5 — Progresso e Home

- Persistência periódica.
- Flush em pausa/troca.
- Recuperação após reload.
- Continue watching.
- Agregação de progresso.
- Home visual de biblioteca.

**Saída:** jornada principal completa.

## Fase 6 — Estabilização

- Testes E2E.
- Testes de falha TDLib/rede.
- Concorrência de progresso.
- Limpeza de arquivos temporários.
- Logs e diagnóstico.
- Documentação de execução e backup.

**Saída:** MVP local utilizável e reproduzível.

## Não antecipar

Não desenvolver antes de necessidade:
- login multiusuário;
- RBAC;
- microsserviços;
- mensageria externa;
- transcodificação;
- IA para classificação;
- app mobile;
- sincronização de progresso em nuvem.


## Regra de execução e validação

A Fase 0 deve incluir uma PoC de viabilidade do TDLib antes de consolidar a implementação da integração e do streaming. Cada fase deve seguir `workflows/development-workflow.md`, passar pelos gates de `workflows/quality-gates.md` e atualizar `project-state.md`. O plano de fases é uma sequência de entregas, não autorização para ignorar dependências técnicas descobertas durante a PoC.
