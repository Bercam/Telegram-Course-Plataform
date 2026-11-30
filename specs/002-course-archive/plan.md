# Plan 002 — Ações do cartão e exportação ZIP

- Spec: [spec.md](./spec.md)
- Status: Implementado; compilação frontend/backend aprovada

## Design

- Frontend `CourseListComponent`: botão de três pontos por cartão, menu fechado por padrão e modal de seleção/andamento da exportação.
- Backend `course`: novos endpoints para iniciar, consultar e baixar exportações. DTOs explicitam ID, estado, progresso, erro e URL de download.
- `CourseArchiveService`: cria snapshot imutável do curso/aulas/IDs Telegram/arquivos locais dentro de uma transação curta; executa exportação em executor limitado, com no máximo um ZIP por vez e fila curta.
- A exportação processa aulas em ordem de posição. Usa arquivo local pronto quando disponível; caso contrário baixa o arquivo permitido pela TDLib, sequencialmente. Cada aula é copiada em streaming para `ZipOutputStream` em arquivo temporário.
- Nomes e segmentos são sanitizados. Layout numerado usa a raiz; layout por tópicos usa módulo/tópico/número-título. Extensão existente é preservada quando disponível; `.mp4` é o fallback.
- Estado de job é mantido em memória. Arquivos exportados expiram após uma hora; falha remove o ZIP parcial.

## API

- `POST /api/v1/courses/{courseId}/exports` com `{ structure: "NUMBERED" | "TOPIC_FOLDERS" }` inicia job e retorna 202.
- `GET /api/v1/courses/exports/{jobId}` retorna estado e progresso.
- `GET /api/v1/courses/exports/{jobId}/download` retorna ZIP somente no estado COMPLETED; em outro estado retorna conflito.

## Falhas, segurança e compatibilidade

- Não há migração de banco nem mudança em endpoints existentes.
- O limite de executor rejeita novas exportações quando a fila estiver cheia, com erro de conflito legível.
- Download TDLib tem timeout por aula; falha interrompe exportação e remove o artefato incompleto.
- Caminhos do ZIP nunca usam segmentos sem sanitização, evitando traversal e nomes incompatíveis com Windows.
- Nenhum conteúdo é enviado ao Telegram; exporta-se somente o que a conta pode acessar.
- O job não sobrevive a reinício. Diretório temporário pode ser limpo na inicialização e jobs expirados são removidos ao consultar/iniciar exportações.

## Estratégia de validação

- Verificar consulta/DTO, ZIP numerado, ZIP por tópicos, sanitização, progresso e falhas de download.
- Validar menu/modal em viewport de cartão e controles por teclado.
- Conferir limite de simultaneidade e limpeza do ZIP parcial.

## Playlist lateral

O `CoursePlayerComponent` mantém a lista com rolagem própria. Ao atualizar o episódio ativo após a renderização Angular, centraliza a aula ativa; o grupo e tópico atuais permanecem expandidos. A mudança não afeta APIs nem persistência.
