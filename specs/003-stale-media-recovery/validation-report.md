# Relatório de Validação — Recuperação de mídia local ausente

- **Data:** 2026-11-30
- **Escopo:** AC-001 a AC-003 da spec 003.

## Implementação

- A rota de stream detecta quando `READY` aponta para ativo/arquivo inexistente, apaga o ativo obsoleto, registra `REMOTE` e utiliza o fallback TDLib.
- O caminho local continua igual quando o arquivo existe.

## Verificações automatizadas

| Check | Comando | Resultado |
|---|---|---|
| Testes de mídia | `mvn -q -Dtest=MediaControllerTest,MediaServiceTest test` (em `backend/`) | PASS — 12 testes, 0 falhas/erros |
| `git diff --check` | `git diff --check` | PASS |

## QA

- Cenário READY com arquivo inexistente encaminha a requisição à TDLib e executa recuperação do registro: PASS.
- Regressões dos caminhos READY local, Range e REMOTE: cobertas pela suíte direcionada.
- Execução com Telegram conectado e arquivo real: NÃO VERIFICADA nesta sessão.

## Riscos e limitações

- Recuperar o vídeo exige que a conta TDLib ainda tenha acesso à mensagem de origem.

## Veredito

**BLOCKED para validação real de Telegram; PASS nos testes unitários direcionados.**
