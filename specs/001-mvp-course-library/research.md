# Spike de Viabilidade Técnica — TDLib (Fase 0)

- **Feature:** `specs/001-mvp-course-library`
- **Responsável:** Manager / Architect
- **Data de início:** 2026-11-26
- **Status:** Planejado / Em Validação (Gate 0)

---

## 1. Contexto e Objetivo da Prova de Conceito (PoC)

O objetivo desta PoC é mitigar o principal risco de engenharia do projeto antes do desenvolvimento da aplicação principal: **a viabilidade técnica da integração do cliente de usuário Telegram via TDLib no ecossistema Java (Java 25 no Windows 11 x64) sem o uso de Python**.

A premissa arquitetural estabelecida no [ADR 0002](../../adr/0002-tdlib-user-client.md) e na [Constituição do Projeto](../../.specify/memory/constitution.md) descarta o uso da Telegram Bot API para importação de histórico e define a TDLib como cliente principal. Esta PoC deve comprovar de forma prática e mensurável que:
1. É viável carregar e executar a TDLib em ambiente Windows local com Java 25.
2. A autenticação do usuário funciona e a sessão persiste de maneira segura entre reinícios da aplicação.
3. É possível descobrir canais/grupos autorizados e paginar o histórico de mensagens.
4. Mensagens com conteúdo de vídeo são corretamente identificadas e seus metadados extraídos.
5. Arquivos de vídeo podem ser baixados via TDLib e são passíveis de streaming (HTTP byte-range) e reprodução direta no navegador (HTML5 Video).

---

## 2. Escopo do Spike (Fase 0)

O spike será executado de forma estritamente isolada em um módulo de protótipo (`poc/tdlib-spike`), sem acoplamento com o domínio de negócio, banco PostgreSQL ou framework web completo.

### Itens Dentro do Escopo da PoC:
- **Binding e Carregamento:** Avaliar carregamento da TDLib (JNI nativo vs TDLib JSON interface via C-bindings/JNA/FFM).
- **Ciclo de Vida de Autenticação:** Autenticação interativa via console (número de telefone, código de verificação recebido, senha 2FA se ativa).
- **Persistência de Sessão:** Armazenamento em diretório local protegido (`.tdlib-session/`), reinício do processo e validação de reautenticação automática (`authorizationStateReady`).
- **Descoberta e Histórico:** Listagem de chats aos quais o usuário tem acesso e leitura de histórico com paginação reversa (`from_message_id`).
- **Extração de Metadados de Vídeo:** Detecção de `messageVideo` e `messageDocument` com mime-types suportados (`video/mp4`, etc.) e leitura de duração, resolução e tamanho.
- **Download e Verificação de Mídia:** Download sob demanda de um vídeo de teste, verificação do tamanho em bytes e integridade.
- **Teste de Compatibilidade de Streaming:** Verificação se o formato do vídeo baixado suporta streaming com cabeçalho `Range` e reprodução no navegador sem necessidade de transcodificação.

### Fora de Escopo da PoC:
- Persistência em banco de dados relacional (PostgreSQL).
- Criação de APIs REST ou interface gráfica Angular.
- Transcodificação de vídeo ou suporte a formatos não reproduzíveis nativamente em navegadores.
- Lógica de domínio de cursos, aulas ou progress engine.

---

## 3. Critérios de Aceitação Observáveis (Gate 0)

Para que o Gate 0 seja aprovado e a implementação da Fase 1 e seguintes seja autorizada, todos os critérios abaixo devem ser verificados com evidências registradas:

| ID | Critério de Aceitação | Método de Verificação | Evidência Requerida |
|---|---|---|---|
| **AC-001** | Carregamento da biblioteca nativa TDLib no Windows 11 x64 na JVM Java 25. | Execução de teste/comando de inicialização sem erros de linkagem ou falhas nativas. | **PASS** — Verificado em 26/11/2026. Binários `tdlight-natives:windows_amd64` (v4.0.597) carregados com sucesso no Java 25.0.4.1 (Amazon Corretto) no Windows 11 amd64. |
| **AC-002** | Fluxo de autenticação interativo atinge `authorizationStateReady`. | Login executado com conta de teste autorizada via console. | **PASS** — Verificado em 26/11/2026. Login interativo executado com sucesso e banco de dados gerado em `.tdlib-session/data/db.sqlite`. |
| **AC-003** | Persistência e restauração segura da sessão sem re-autenticação. | Encerrar o processo Java e reiniciá-lo usando o mesmo diretório de banco de dados TDLib. | **PASS** — Verificado em 26/11/2026. Processo reiniciado restaurou a sessão imediatamente (`authorizationStateReady`) para o usuário autenticado (ID: 7322240483, Nome: 'Pedro') sem solicitar credenciais. |
| **AC-004** | Higiene de segurança e ausência de segredos. | Inspeção de logs de execução, arquivos no disco e verificação de regras de ignore. | **PASS** — Verificado em 26/11/2026. Nenhum código de SMS, senha, hash ou token gravado em logs. Arquivos `.env` e pasta `.tdlib-session/` blindados pelo `.gitignore`. |
| **AC-005** | Descoberta de chats e paginação de histórico. | Listar chats e carregar ao menos 2 páginas consecutivas de mensagens de um chat de teste. | **PASS** — Verificado em 26/11/2026. 185 chats recuperados. Paginação validada no chat 'Cursos On Demand 24/7' (-1002369851034): Página 1 (1 msg), Página 2 via `from_message_id = 52529463296` (15 msgs). |
| **AC-006** | Identificação e mapeamento de mensagens com vídeo. | Processar mensagens do histórico e identificar vídeos com seus metadados (duração, dimensões, tamanho). | **PASS** — Verificado em 26/11/2026. Vídeo localizado (MsgID=196083712): Duração=109s, Dimensões=1080x1920, Tamanho=119.026.489 bytes, Mime='video/mp4', FileID=2057. |
| **AC-007** | Download de arquivo de mídia e integridade. | Solicitar download de um vídeo de teste via TDLib e checar término do download. | **PASS** — Verificado em 26/11/2026. Arquivo `Tutorialmobile.mp4` baixado via TDLib em `.tdlib-session/files/videos/`. Tamanho no disco (119.026.489 bytes) idêntico ao esperado no metadado. |
| **AC-008** | Viabilidade de reprodução web e HTTP byte-range. | Submeter o vídeo a uma verificação de container/codec e teste de requisição HTTP parcial (`Range: bytes=0-1024`). | **PASS** — Verificado em 26/11/2026. Mini-servidor HTTP local respondeu com `206 Partial Content`, `Content-Range: bytes 0-1023/119026489`, entregando exatamente 1024 bytes. Formato nativo MP4/H.264 pronto para HTML5 Video. |
| **AC-009** | Decisão de arquitetura JNI vs JSON Interface registrada. | Documentação das vantagens, desvantagens, estabilidade e complexidade de build encontradas. | **PASS** — Verificado em 26/11/2026. Decisão ratificada: adotar os bindings pré-compilados JNI do TDLight encapsulados sob a porta `TelegramClient`, mantendo o domínio desacoplado de classes nativas. |

---

## 4. Plano de Validação Passo a Passo

O plano de validação será conduzido nas seguintes etapas sequenciais:

```
[Etapa 1: Setup do Spike]
        │
        ▼
[Etapa 2: Carregamento Nativo TDLib]
        │
        ▼
[Etapa 3: Autenticação e Persistência de Sessão]
        │
        ▼
[Etapa 4: Descoberta de Chats e Paginação]
        │
        ▼
[Etapa 5: Mapeamento e Download de Vídeo]
        │
        ▼
[Etapa 6: Teste de Streaming e Compatibilidade Web]
        │
        ▼
[Etapa 7: Emissão do Relatório de Validação do Gate 0]
```

### Detalhamento das Etapas:

1. **Etapa 1 — Criação da estrutura mínima do Spike (T001):**
   - Criar diretório `poc/tdlib-spike/` com build Maven autônomo (Java 25).
   - Definir dependências mínimas para comunicação com TDLib (avaliar bibliotecas existentes como `tdlight-java` ou wrapper JNI/JNA direto).

2. **Etapa 2 — Carregamento da TDLib no SO Alvo (T002):**
   - Obter/preparar binários nativos de TDLib para Windows 64-bit (`tdjson.dll` ou `tdjni.dll`).
   - Validar carregamento no Windows 11 com Java 25.
   - Documentar requisitos de runtime (ex.: Microsoft Visual C++ Redistributable, OpenSSL, Zlib).

3. **Etapa 3 — Autenticação e ciclo de vida de sessão (T003, T004):**
   - Configurar parâmetros TDLib (`api_id`, `api_hash`, diretórios de dados locais).
   - Executar handshake interativo via terminal console protegido.
   - Testar o encerramento ordenado (`close()`) e inicialização subsequente para validar a retomada sem novo login.

4. **Etapa 4 — Descoberta de chats e leitura paginada (T005, T006):**
   - Executar chamada para obter a lista de chats.
   - Selecionar um canal/grupo de teste autorizado.
   - Paginá-lo utilizando `getChatHistory` com `from_message_id`, registrando os limites por chamada.

5. **Etapa 5 — Mapeamento de mensagens e download de vídeo (T007, T008):**
   - Filtrar mensagens contendo vídeo e registrar metadados operacionais.
   - Disparar o download de um arquivo de teste usando a chamada assíncrona da TDLib (`downloadFile`).
   - Monitorar updates de progresso (`updateFile`) até o estado completo.

6. **Etapa 6 — Verificação de streaming e codec:**
   - Servir o arquivo localmente por um mini-servidor HTTP local que suporte `Range: bytes=`.
   - Testar abertura em navegador moderno e verificar se seek é fluido e sem transcodificação.

7. **Etapa 7 — Síntese e decisão técnica (T009):**
   - Consolidar resultados no relatório de validação da Fase 0.
   - Apresentar recomendação formal para o Gate 0: PASS / BLOCKED / PASS WITH LIMITATIONS.

---

## 5. Riscos e Mitigações do Spike

| Risco | Impacto | Mitigação |
|---|---|---|
| Incompatibilidade da DLL nativa com Java 25 no Windows | Bloqueio do spike | Avaliar TDLib JSON interface via JNA ou wrapper FFM como alternativa a JNI nativo. |
| Rate limiting do Telegram (`FLOOD_WAIT`) durante testes | Atraso nos testes | Utilizar chamadas controladas com delays e testar preferencialmente em chats pequenos de teste. |
| Vazamento acidental de credenciais nos logs | Violação de segurança/governança | Sanitizar estritamente os logs de console e forçar entrada sensível via `System.console().readPassword()` ou variáveis de ambiente locais. |
| Formato de vídeo não suportado por navegadores | Falha de reprodução sem transcodificação | Identificar codecs durante o spike (h264 vs hevc) e documentar limitações de formato no MVP. |
