# Especificação do Produto

## 1. Visão

Uma biblioteca pessoal de cursos integrada ao Telegram. Cada grupo ou canal adicionado pelo usuário passa a ser exibido como um curso. A plataforma identifica vídeos publicados, organiza as aulas e oferece reprodução contínua com retomada automática.

## 2. Problema

O conteúdo de cursos costuma ficar disperso em grupos e canais. Encontrar a aula correta, lembrar onde parou e acompanhar o que já assistiu exige navegação manual pelo Telegram.

## 3. Objetivos

- Transformar chats selecionados em uma biblioteca visual de cursos.
- Reduzir a ação para retomar os estudos a um clique.
- Apresentar aulas em uma playlist lateral, semelhante a plataformas de streaming.
- Salvar o progresso automaticamente, com baixa perda em caso de fechamento inesperado.
- Manter a integração simples e local para facilitar testes e uso inicial.

## 4. Personas e contexto

**Usuário do MVP:** uma pessoa, proprietária da conta Telegram conectada, executando a aplicação localmente.

Não há cadastro público, papéis, times ou gestão de usuários no MVP.

## 5. Jornada principal

1. Abrir a aplicação.
2. Conectar a conta Telegram uma única vez.
3. Abrir “Adicionar curso”.
4. Escolher um grupo/canal da lista de chats acessíveis.
5. Confirmar a importação.
6. Ver o curso na Home.
7. Abrir o curso ou clicar em “Continuar assistindo”.
8. Reproduzir uma aula e navegar pelas demais na playlist lateral.
9. Fechar a aplicação e retornar posteriormente.
10. Retomar da última aula e posição salvas.

## 6. Requisitos funcionais

| ID | Requisito | Prioridade |
|---|---|---|
| FR-001 | Conectar uma conta Telegram via TDLib | Must |
| FR-002 | Exibir chats acessíveis à conta | Must |
| FR-003 | Adicionar um chat como curso | Must |
| FR-004 | Impedir duplicação do mesmo chat na biblioteca | Must |
| FR-005 | Importar mensagens históricas em páginas | Must |
| FR-006 | Identificar mensagens que contenham vídeo suportado | Must |
| FR-007 | Criar aulas com título, duração, posição e referência de origem | Must |
| FR-008 | Exibir cursos na Home | Must |
| FR-009 | Exibir aulas em ordem cronológica na página do curso | Must |
| FR-010 | Reproduzir uma aula no player web | Must |
| FR-011 | Exibir playlist lateral e permitir troca de aula | Must |
| FR-012 | Salvar progresso periodicamente e em eventos de pausa/troca | Must |
| FR-013 | Retomar a última aula e posição | Must |
| FR-014 | Exibir progresso percentual por aula e curso | Must |
| FR-015 | Sincronizar novas mensagens de chats adicionados | Should |
| FR-016 | Remover curso da biblioteca sem apagar mensagens do Telegram | Must |

## 7. Requisitos não funcionais

- **NFR-001 — Local-first:** execução local documentada, com dependências via Docker Compose.
- **NFR-002 — Segurança:** backend escutando em `127.0.0.1` por padrão; sessão TDLib e segredos fora do Git.
- **NFR-003 — Integridade:** unicidade por chat + message ID e por usuário lógico + aula.
- **NFR-004 — Resiliência:** sincronização retomável após reinício.
- **NFR-005 — Performance:** paginação no histórico e carregamento lazy da biblioteca.
- **NFR-006 — Progresso:** janela normal de persistência de até 5 segundos, com flush em pausa/troca quando possível.
- **NFR-007 — Mídia:** reprodução com seek e suporte a HTTP Range quando o formato/armazenamento permitir.
- **NFR-008 — Manutenibilidade:** monólito modular, contratos explícitos e testes automatizados.

## 8. Regras de negócio

- Um chat só pode estar associado uma vez à biblioteca.
- O chat adicionado representa um curso; o título pode ser apresentado conforme o nome do chat.
- Apenas mensagens com mídia de vídeo suportada tornam-se aulas no MVP.
- Aulas são ordenadas inicialmente por data/message ID ascendente.
- Mensagens sem vídeo são ignoradas no catálogo, mas podem ser consideradas futuramente para extração de contexto.
- O progresso é salvo em segundos inteiros.
- Uma aula é concluída quando a posição alcançar 90% da duração; a regra deve ser centralizada e testável.
- Ao trocar de aula, a posição atual deve ser persistida antes da navegação sempre que possível.
- “Continuar assistindo” aponta para a última aula não concluída com progresso; se não houver, aponta para a primeira aula ainda não concluída; se todas estiverem concluídas, aponta para a primeira aula ou apresenta estado concluído.

## 9. Fora de escopo

Ver constituição. Em especial, sem multiusuário, SaaS, bot Telegram, IA, comentários, avaliações, quizzes, pagamentos, microsserviços e Python.

## 10. Critérios de sucesso do MVP

- Usuário consegue autenticar a conta Telegram e listar chats.
- Usuário consegue adicionar um chat com vídeos e vê-lo como curso.
- Importação não cria aulas duplicadas quando executada novamente.
- Usuário reproduz um vídeo e consegue avançar/retroceder.
- Ao pausar e fechar a aplicação, o progresso previamente persistido é recuperado.
- A Home permite continuar o último curso com uma ação principal.
- A remoção do curso não altera o conteúdo original no Telegram.
