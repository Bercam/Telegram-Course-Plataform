# Arquitetura

## 1. Estilo

**Monólito modular**, executado como uma aplicação Spring Boot, com frontend Angular separado durante desenvolvimento e servido pelo mesmo host ou proxy em execução local.

Não separar serviços até existir uma necessidade concreta de escala, isolamento ou ciclo de deploy independente.

## 2. Stack aprovada para o MVP

| Camada | Tecnologia |
|---|---|
| Runtime | Java 25 |
| Backend | Spring Boot 3.5.x |
| Build | Maven Wrapper |
| API | Spring MVC + REST |
| Segurança local | Bind loopback; sem login de aplicação no MVP |
| Persistência | PostgreSQL |
| ORM | Spring Data JPA / Hibernate |
| Migrações | Flyway |
| Validação | Jakarta Bean Validation |
| Mapeamento | MapStruct, se reduzir boilerplate |
| Integração Telegram | TDLib Java/JNI |
| Frontend | Angular standalone + TypeScript strict |
| Estado frontend | Signals + RxJS |
| Player | HTML5 `<video>` |
| Testes backend | JUnit 5, Mockito, Testcontainers |
| Testes frontend | Testes Angular e E2E com Playwright |
| Ambiente | Docker Compose |

### Nota de versão

Spring Boot 3.5.x é a escolha conservadora para o MVP por suportar Java 25 e reduzir o risco de migração de ecossistema enquanto a integração JNI é validada. Spring Boot 4 pode ser reavaliado depois da prova de conceito TDLib e da validação das dependências. Fixar a versão patch no `pom.xml`; não usar versão dinâmica.

Angular deve ser criado com a versão estável suportada no momento do bootstrap, fixada no lockfile.

## 3. Visão de componentes

```mermaid
flowchart TB
    Browser[Angular Web App]
    API[Spring Boot REST API]

    subgraph Application[Spring Boot Modular Monolith]
      Catalog[Catalog Module]
      Course[Course Module]
      Lesson[Lesson Module]
      Progress[Progress Module]
      Telegram[Telegram Integration Module]
      Media[Media Module]
      Sync[Sync Orchestrator]
    end

    DB[(PostgreSQL)]
    TD[TDLib / Telegram Account]
    FS[(Local Media Storage)]

    Browser --> API
    API --> Catalog
    API --> Course
    API --> Lesson
    API --> Progress
    API --> Media
    Catalog --> Course
    Sync --> Telegram
    Telegram --> TD
    Course --> DB
    Lesson --> DB
    Progress --> DB
    Telegram --> DB
    Media --> FS
    Media --> DB
```

## 4. Módulos e responsabilidades

### `telegram`
- Adaptador TDLib.
- Máquina de estados de autorização.
- Listagem de chats.
- Consulta paginada de histórico.
- Conversão de mensagens TDLib para modelos internos.
- Download de arquivos via TDLib.
- Tratamento de updates em ordem.

### `course`
- Cadastro e remoção de cursos.
- Associação com `TelegramSource`.
- Consulta de biblioteca.
- Resumo de progresso agregado.

### `lesson`
- Identificação e persistência de aulas.
- Ordenação.
- Metadados de vídeo.
- Associação com arquivo de mídia.

### `progress`
- Leitura e escrita do progresso.
- Regra de conclusão.
- Resolução de “continuar assistindo”.
- Controle de concorrência e idempotência.

### `media`
- Estado do arquivo local.
- Download sob demanda.
- Streaming HTTP com Range.
- Validação de acesso local ao arquivo.
- Cache e limpeza futura.

### `sync`
- Orquestração de importações.
- Controle de estado e cursor.
- Retry com backoff.
- Deduplicação.
- Execução assíncrona sem manter transações abertas.

## 5. Estrutura de pacotes sugerida

```text
com.bercam.courseplatform
├── CoursePlatformApplication.java
├── shared
│   ├── config
│   ├── error
│   └── persistence
├── telegram
│   ├── domain
│   ├── application
│   ├── infrastructure
│   └── api
├── course
│   ├── domain
│   ├── application
│   ├── infrastructure
│   └── api
├── lesson
│   ├── domain
│   ├── application
│   ├── infrastructure
│   └── api
├── progress
│   ├── domain
│   ├── application
│   ├── infrastructure
│   └── api
├── media
│   ├── domain
│   ├── application
│   ├── infrastructure
│   └── api
└── sync
    ├── application
    └── infrastructure
```

Preferir organização vertical por módulo. Não criar camadas genéricas compartilhadas sem uso real.

## 6. Fluxos principais

### Adicionar curso

1. Angular solicita lista de chats.
2. Backend consulta o adaptador TDLib.
3. Usuário seleciona um chat.
4. Backend valida se a origem já está cadastrada.
5. Transação cria `TelegramSource` e `Course`.
6. Um trabalho de sincronização é iniciado.
7. API retorna o curso e o estado `SYNCING`.
8. A UI consulta o status e apresenta aulas conforme são importadas.

### Importação

1. Carregar o cursor persistido.
2. Consultar páginas do histórico.
3. Mapear mensagens com vídeo.
4. Fazer upsert por `(telegram_source_id, telegram_message_id)`.
5. Atualizar metadados e cursor na mesma transação curta.
6. Continuar até alcançar o limite de importação ou o início do histórico.
7. Marcar sincronização como concluída ou parcial.

### Reprodução

1. Angular solicita metadados da aula e progresso.
2. Backend resolve arquivo local ou inicia download TDLib.
3. Quando arquivo estiver disponível, player solicita stream.
4. Backend responde com suporte a Range.
5. Angular salva posição periodicamente.

## 7. Processamento assíncrono

No MVP, utilizar executor limitado e persistência do estado de sincronização no PostgreSQL. Não adicionar RabbitMQ/Kafka.

- Limitar concorrência de importação e download.
- Não bloquear threads HTTP esperando download completo.
- Usar `@Transactional` apenas em operações de banco.
- Aplicar retry com backoff para erros transitórios.
- Persistir status/cursor para retomada após reinício.

Virtual Threads podem ser avaliadas para I/O bloqueante, mas não são requisito. A interface TDLib é assíncrona; não envolver chamadas nativas em loops bloqueantes sem justificativa.

## 8. Segurança local

- Bind do backend em `127.0.0.1`.
- CORS limitado à origem Angular local.
- Segredos via variáveis de ambiente/arquivo ignorado pelo Git.
- Diretório TDLib fora do repositório e com permissões restritas.
- Não expor endpoint de stream para a rede local por padrão.
- Se houver acesso remoto futuro, implementar autenticação, autorização, CSRF/CORS apropriados, TLS e proteção de sessão antes de alterar o bind.

## 9. Observabilidade mínima

- Logs estruturados com `courseId`, `sourceId`, `syncRunId` e `lessonId`.
- Nunca registrar tokens, códigos, senhas, API hash ou chave TDLib.
- Métricas básicas: duração de importação, mensagens lidas, aulas criadas/atualizadas, falhas, downloads ativos e bytes transferidos.
- Endpoint de health check para aplicação e PostgreSQL.

## 10. Decisões não tomadas

- Estratégia final de empacotamento da TDLib nativa por SO.
- Se o armazenamento local será substituído por S3/MinIO.
- Se o frontend será servido pelo Spring Boot ou por proxy local.
- Política de retenção/limpeza de arquivos baixados.

Esses pontos devem ser resolvidos por spikes ou ADRs quando a implementação chegar a eles.
