# Spec 001 — Biblioteca de cursos Telegram e retomada de aulas

- **Status:** Aprovado e Implementado
- **Tipo:** Feature vertical MVP
- **Prioridade:** P0

## 1. Objetivo

Permitir que o usuário conecte uma conta Telegram, adicione grupos/canais como cursos, importe vídeos existentes e assista às aulas em uma interface web com playlist e retomada automática.

## 2. User stories

- Como usuário, quero conectar minha conta Telegram para acessar os chats dos quais participo.
- Como usuário, quero selecionar um chat e adicioná-lo como curso.
- Como usuário, quero ver as aulas de um curso em ordem cronológica.
- Como usuário, quero reproduzir uma aula sem abrir o Telegram.
- Como usuário, quero continuar de onde parei.
- Como usuário, quero remover um curso da minha biblioteca sem alterar o grupo original.

## 3. Cenários

### Scenario A — Conectar Telegram

**Given** a aplicação está sem sessão Telegram autenticada  
**When** o usuário inicia a conexão e fornece os dados solicitados pelo fluxo TDLib  
**Then** a aplicação alcança estado `READY`  
**And** a sessão é persistida localmente de forma protegida  
**And** nenhum código/senha é registrado em log.

### Scenario B — Adicionar curso

**Given** Telegram está conectado  
**And** o chat ainda não está na biblioteca  
**When** o usuário seleciona o chat e confirma  
**Then** um curso é criado associado à origem  
**And** a sincronização é iniciada  
**And** a UI apresenta estado de importação.

### Scenario C — Evitar duplicidade

**Given** um chat já está associado a um curso  
**When** o usuário tenta adicioná-lo novamente  
**Then** a aplicação informa que o chat já foi adicionado  
**And** não cria novo curso.

### Scenario D — Importar histórico

**Given** um curso está em sincronização  
**When** páginas de histórico são processadas  
**Then** mensagens com vídeos suportados são mapeadas para aulas  
**And** aulas são únicas por origem e message ID  
**And** a ordem de exibição é cronológica ascendente  
**And** o cursor permite retomar após falha/reinício.

### Scenario E — Reproduzir aula

**Given** uma aula possui mídia disponível localmente  
**When** o usuário abre a aula  
**Then** o player carrega o vídeo  
**And** a playlist lateral exibe aulas do curso  
**And** o usuário pode selecionar outra aula.

### Scenario F — Preparar mídia remota

**Given** a mídia ainda não foi baixada  
**When** o usuário tenta reproduzi-la  
**Then** o backend inicia download sob demanda  
**And** a UI exibe estado de preparação  
**And** o player só inicia quando o arquivo estiver pronto.

### Scenario G — Salvar progresso

**Given** o usuário está reproduzindo uma aula  
**When** passam até cinco segundos ou ocorre pausa/troca de aula  
**Then** o frontend envia a posição  
**And** o backend persiste o progresso sem duplicar registros  
**And** a API retorna a posição efetivamente persistida.

### Scenario H — Retomar

**Given** existe progresso salvo para a última aula acessada  
**When** o usuário clica em “Continuar assistindo”  
**Then** a aplicação abre a aula correta  
**And** posiciona o player na última posição persistida após `loadedmetadata`.

### Scenario I — Remover curso

**Given** um curso está na biblioteca  
**When** o usuário confirma a remoção  
**Then** o curso deixa de aparecer na biblioteca  
**And** mensagens e conteúdo do Telegram permanecem intactos.

## 4. Requisitos funcionais

- FR-001: autenticação TDLib de conta de usuário.
- FR-002: listagem paginada de chats.
- FR-003: adicionar/remover chat como curso.
- FR-004: importação paginada de histórico.
- FR-005: identificação de mensagens com vídeo.
- FR-006: upsert idempotente de aulas.
- FR-007: ordenação cronológica.
- FR-008: biblioteca Home.
- FR-009: detalhe de curso com playlist.
- FR-010: player com seek.
- FR-011: download sob demanda.
- FR-012: streaming com HTTP Range.
- FR-013: salvamento periódico de progresso.
- FR-014: salvamento em pausa/troca.
- FR-015: retomada de aula/posição.
- FR-016: progresso agregado do curso.

## 5. Requisitos não funcionais

- NFR-001: aplicação local-first.
- NFR-002: backend bound em loopback.
- NFR-003: sessão Telegram e segredos fora do Git.
- NFR-004: sincronização retomável.
- NFR-005: chamadas TDLib e downloads fora de transações JPA.
- NFR-006: progresso com perda normal máxima aproximada de cinco segundos.
- NFR-007: API paginada.
- NFR-008: logs sem credenciais.

## 6. Fora de escopo

Multiusuário, acesso remoto, Bot API, Python, microsserviços, mensageria, transcodificação, quizzes, comentários, pagamentos, IA, app mobile.

## 7. Questões de validação técnica

- TDLib JNI funciona no SO de desenvolvimento?
- Qual é a estratégia de distribuição da biblioteca nativa?
- Quais tipos de mídia e formatos aparecem nos grupos reais?
- O arquivo baixado via TDLib é reproduzível diretamente pelo browser?
- Qual estratégia de polling/updates fornece sincronização incremental robusta?

Essas questões devem ser resolvidas pelo spike TDLib antes da feature completa.
