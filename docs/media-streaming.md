# Mídia e Streaming

## 1. Objetivo

Reproduzir no navegador vídeos originados de mensagens Telegram, com seek, pause, retomada e playlist lateral.

## 2. Decisão inicial

Download e cache sob demanda em armazenamento local. Não baixar toda a biblioteca na importação.

O PostgreSQL guarda metadados e estado; os bytes ficam no filesystem local em um diretório configurável fora do repositório.

A interface de storage deve permitir trocar futuramente filesystem por object storage sem alterar domínio.

```java
public interface MediaStorage {
    StoredMedia store(InputStream input, MediaMetadata metadata);
    Resource open(String storageKey);
    boolean exists(String storageKey);
    void delete(String storageKey);
}
```

## 3. Estados de mídia

```text
REMOTE -> QUEUED -> DOWNLOADING -> READY
                         |
                         +------> FAILED
REMOTE ------------------------> RESTRICTED
```

- `REMOTE`: arquivo existe no Telegram, não está local.
- `QUEUED`: download solicitado.
- `DOWNLOADING`: download em andamento.
- `READY`: arquivo completo e validado localmente.
- `FAILED`: erro recuperável ou permanente, acompanhado de código.
- `RESTRICTED`: indisponível por restrição de conteúdo/permissão.

## 4. Fluxo de reprodução

1. Frontend pede estado da mídia.
2. Se `READY`, recebe URL de stream.
3. Se `REMOTE`, backend enfileira download e retorna `202`/estado.
4. Frontend exibe estado de preparação e consulta status com polling moderado.
5. Quando `READY`, inicializa o player.
6. O browser envia requisições Range durante reprodução/seek.
7. Backend serve somente o arquivo associado à aula.

Não enviar arquivo inteiro em memória. Usar streaming de bytes com suporte a intervalos.

## 5. HTTP Range

Comportamento esperado:
- Request sem Range: `200 OK` e corpo completo, se suportado.
- Request com Range válido: `206 Partial Content`.
- Headers: `Accept-Ranges: bytes`, `Content-Range`, `Content-Length`, `Content-Type`.
- Range inválido: `416 Range Not Satisfiable`.
- Arquivo ainda indisponível: `202 Accepted` ou `409 Conflict` conforme contrato.
- Arquivo não encontrado: `404`.

Testar:
- início do arquivo;
- intervalo intermediário;
- último byte;
- múltiplos ranges (pode responder `416`/não suportado no MVP, desde que documentado);
- arquivo vazio;
- cliente desconectando durante stream.

## 6. Integridade

- Download para arquivo temporário.
- Validar tamanho e estado final.
- Renomear atomicamente para chave definitiva após conclusão.
- Não marcar `READY` antes de arquivo completo.
- Limpar temporários órfãos no startup.
- Caminho final calculado pelo backend; nunca concatenar input do usuário ao path.
- Impedir path traversal.
- Verificar mime type e tamanho.

## 7. Formatos

MVP reproduz formatos aceitos pelos navegadores-alvo via HTML5 Video. Não adicionar transcodificação automática inicialmente.

Se um vídeo não for reproduzível, apresentar erro claro. Transcodificação/HLS poderá ser avaliada posteriormente com base em formatos reais encontrados.

## 8. Cache e limpeza

- Manter arquivos baixados para evitar downloads repetidos.
- Não criar política automática de remoção no primeiro MVP.
- Expor métricas de espaço usado.
- Planejar uma ação futura de limpar cache, protegendo arquivos em uso.
- Não duplicar arquivo idêntico sem necessidade; deduplicação por hash pode ser evolução posterior, não requisito inicial.

## 9. Segurança e direitos

- Servir mídia somente pela aplicação local.
- Não expor caminhos físicos.
- Não contornar restrições de conteúdo do Telegram.
- Armazenar apenas conteúdo ao qual a conta tem acesso e cuja utilização é autorizada.
