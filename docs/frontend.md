# Frontend Angular

## 1. Experiência

Interface escura inspirada em plataformas de streaming, com foco em acesso rápido ao conteúdo.

## 2. Telas do MVP

### Home / Biblioteca

- Header com marca e ação “Adicionar curso”.
- Seção “Continuar assistindo” em destaque.
- Seção “Meus cursos”.
- Cards com capa (quando disponível), título, número de aulas e progresso.
- Estados vazios e de sincronização.
- Ação de remover curso.

### Adicionar curso

- Estado da conexão Telegram.
- Botão para conectar/desconectar.
- Lista pesquisável de chats acessíveis.
- Indicação de chats já adicionados.
- Confirmação antes de importar.
- Progresso da importação.

### Página do curso

- Título e metadados.
- Barra de progresso.
- Ação “Continuar”.
- Lista de aulas ordenada.
- Duração e estado de conclusão por aula.

### Player

- Vídeo em destaque.
- Playlist lateral com aulas.
- Aula atual destacada.
- Aulas concluídas identificadas.
- Controles nativos inicialmente.
- Indicador de salvamento de progresso.
- Navegação anterior/próxima.
- Tratamento de mídia em preparação/indisponível.

## 3. Estrutura sugerida

```text
src/app/
├── core/
│   ├── api/
│   ├── models/
│   └── services/
├── features/
│   ├── home/
│   ├── telegram-connection/
│   ├── course-library/
│   ├── course-detail/
│   ├── lesson-player/
│   └── progress/
├── shared/
│   ├── components/
│   └── pipes/
├── app.config.ts
└── app.routes.ts
```

## 4. Diretrizes

- Standalone components.
- TypeScript strict.
- Lazy loading por feature.
- Signals para estado local/derivado.
- RxJS para HTTP, polling e fluxos assíncronos.
- Reactive Forms para formulários se necessário.
- Evitar introduzir NgRx no MVP sem complexidade real que justifique.
- Não armazenar segredo TDLib no browser.
- Não depender de localStorage como fonte de verdade do progresso.
- Componentes pequenos e focados.
- Acessibilidade: teclado, foco visível, contraste e labels.

## 5. Componentes principais

- `CourseCardComponent`
- `ContinueWatchingComponent`
- `AddCourseDialogComponent`
- `TelegramConnectionComponent`
- `CourseLessonListComponent`
- `VideoPlayerComponent`
- `ProgressIndicatorComponent`
- `SyncStatusComponent`

## 6. Player e ciclo de vida

O player deve:
- receber aula e progresso inicial;
- carregar a URL de stream;
- aguardar `loadedmetadata` para aplicar posição;
- emitir snapshots de progresso;
- cancelar intervalos e subscriptions ao destruir;
- persistir posição antes de trocar de aula;
- tratar `waiting`, `error`, `ended`, `pause` e `seeking`.

Evitar criar `setInterval` independente em vários componentes. Centralizar o tracking em serviço ou componente player com lifecycle controlado.

## 7. Rotas

```text
/                         Home
/courses/add              Adicionar curso
/courses/:courseId        Detalhes do curso
/courses/:courseId/play   Continuar curso
/lessons/:lessonId        Player da aula
```

## 8. Estados de interface obrigatórios

- loading;
- vazio;
- erro recuperável;
- Telegram desconectado;
- sincronizando;
- mídia sendo baixada;
- mídia restrita/indisponível;
- progresso salvando;
- progresso salvo;
- falha de salvamento.
