# Integração Telegram com TDLib

## 1. Decisão

Usar **TDLib como cliente de conta de usuário**. Não usar Telegram Bot API como motor de importação, pois o requisito é acessar histórico preexistente de grupos/canais nos quais a conta já participa.

TDLib fornece bindings Java via JNI e gerencia rede, criptografia e armazenamento local. A integração nativa exige compilar/disponibilizar a biblioteca com suporte JNI para cada ambiente-alvo.

Fontes:
- https://core.telegram.org/tdlib/docs/index.html
- https://core.telegram.org/tdlib/getting-started
- https://core.telegram.org/tdlib/Java_API

## 2. Spike obrigatório antes da implementação completa

Validar em uma aplicação Java isolada:

1. Carregar biblioteca nativa TDLib no SO de desenvolvimento.
2. Criar cliente.
3. Executar fluxo de autorização.
4. Alcançar `authorizationStateReady`.
5. Listar chats.
6. Carregar histórico de um chat de teste.
7. Identificar mensagem com vídeo e metadados.
8. Baixar um arquivo de teste autorizado.
9. Reiniciar processo e validar persistência da sessão.

**Critério de saída:** prova de conceito executável em ambiente de desenvolvimento, com instruções de setup reproduzíveis. Se JNI se mostrar inviável no ambiente escolhido, avaliar TDLib JSON interface como alternativa antes de considerar outra linguagem.

## 3. Adaptador e isolamento

Criar uma porta interna para impedir que classes do domínio dependam dos tipos gerados pela TDLib.

```java
public interface TelegramClient {
    ConnectionState getConnectionState();

    void startAuthentication(String phoneNumber);

    void submitAuthenticationCode(String code);

    void submitAuthenticationPassword(String password);

    List<TelegramChat> listChats(ChatCursor cursor);

    MessagePage getChatHistory(long chatId, long fromMessageId, int limit);

    DownloadHandle downloadFile(long fileId, int priority);

    void close();
}
```

Os tipos acima são modelos internos ilustrativos. Ajustar assinatura para a natureza assíncrona da TDLib e não bloquear o request thread.

Implementação:
- `TdLibTelegramClient`
- `TdLibUpdateDispatcher`
- `TelegramMessageMapper`
- `TelegramAuthorizationCoordinator`

## 4. Autenticação e sessão

- A aplicação inicia o fluxo e responde ao usuário com o estado atual.
- O usuário fornece telefone, código e, se solicitado, senha 2FA.
- A TDLib gerencia o fluxo de autorização e a sessão local.
- Persistir o diretório TDLib em volume/diretório local fora do Git.
- Proteger o diretório e a chave de criptografia com permissões locais.
- Não enviar código, senha 2FA ou chave TDLib ao frontend após o processamento.
- Não registrar esses valores em logs, tracing ou exceptions.
- Fornecer ação de desconectar/limpar sessão com confirmação.

## 5. Descoberta de chats

- Carregar lista principal e, se necessário, arquivos/pastas conforme suporte.
- Tratar `updateNewChat` e atualizações de posição.
- Não assumir que uma única chamada retorna todos os chats.
- Exibir apenas chats acessíveis à conta autenticada.
- O usuário seleciona explicitamente os chats que deseja adicionar como cursos.
- Guardar `chatId` e metadados internos.

## 6. Importação do histórico

`getChatHistory` retorna mensagens em ordem decrescente de `message_id` e aceita paginação por `from_message_id`. O limite máximo documentado por chamada é 100, e TDLib pode retornar menos que o limite solicitado.

Estratégia:
1. Na primeira importação, iniciar pelo histórico mais recente (`from_message_id = 0`).
2. Processar página e mapear vídeos.
3. Guardar o menor `messageId` processado como cursor de histórico.
4. Continuar páginas até atingir início do histórico ou limite configurado.
5. Ordenar aulas no banco por data/message ID ascendente para exibição.
6. Fazer upsert com chave única `(sourceId, messageId)`.
7. Não considerar uma página incompleta como fim do histórico.
8. Guardar cursor e estado de execução para retomada após reinício.

Para sincronização incremental posterior:
- buscar mensagens mais recentes que o cursor de maior `messageId` conhecido;
- tratar mensagens editadas e removidas conforme updates suportados;
- não depender somente de um único cursor se mensagens antigas puderem ser editadas;
- atualizar `lastSyncedAt` apenas após persistência bem-sucedida.

## 7. Identificação de vídeos

Criar um mapper que reconheça os tipos de conteúdo de vídeo suportados pela versão TDLib fixada.

Persistir:
- message ID;
- data;
- texto/caption;
- nome original quando disponível;
- duração;
- largura/altura quando disponíveis;
- tamanho;
- mime type;
- identificador operacional TDLib necessário para download;
- metadados de origem.

Não assumir que toda mensagem com documento é vídeo. Validar mime type/atributos e manter tipos não suportados fora do catálogo do MVP.

Título:
1. caption/texto da mensagem, se não vazio;
2. nome do arquivo sem extensão;
3. fallback `Aula {n}`.

## 8. Downloads

- Iniciar download via TDLib e acompanhar updates de progresso.
- Não bloquear a API aguardando arquivo completo.
- Persistir estado `QUEUED`, `DOWNLOADING`, `READY`, `FAILED` ou `RESTRICTED`.
- Tratar cancelamento, retry e reinício.
- Não presumir que `fileId` é uma chave de negócio durável; reconciliar metadados com TDLib quando necessário.
- Não tentar contornar proteção de conteúdo ou restrições de acesso.

## 9. Concorrência e lifecycle

- Uma instância gerenciada da sessão TDLib no MVP.
- Centralizar dispatch de updates e preservar ordem de recebimento.
- Correlacionar respostas assíncronas a requests.
- Não executar operações bloqueantes de TDLib no event loop de updates.
- Encerrar cliente e liberar recursos no shutdown do Spring.
- Limitar simultaneidade de importação/download.

## 10. Erros

Classificar:
- autorização necessária;
- código/senha inválidos;
- sessão expirada;
- chat inacessível;
- rate limit/flood wait;
- rede indisponível;
- mídia protegida/não baixável;
- erro nativo/JNI;
- erro de parsing de mensagem.

Aplicar retry apenas a erros transitórios. Não repetir automaticamente erros de autorização, permissão ou restrição de conteúdo.
