# Plan 004 — Carregamento do vídeo remoto

- **Status:** Implementado; validação parcial registrada em [validation-report.md](./validation-report.md)
- **Spec:** [spec.md](./spec.md)

## Abordagem

Adicionar uma consulta explícita ao `LessonRepository` que carrega a aula junto de `Course` e `TelegramSource`, e usá-la no controlador de stream. Isso mantém as relações carregadas dentro da consulta sem ampliar transações para operações de rede.

## Impacto

- Sem mudança de banco, migração ou contrato HTTP.
- A consulta adicional é limitada pela chave primária da aula.
- Nenhuma transação será mantida enquanto a TDLib inicia o download.

## Verificação

- Validar build e testes de mídia.
- Repetir uma requisição ao stream remoto; se TDLib não estiver autenticada, esperar erro de integração tratado, nunca erro 500 de lazy loading.
