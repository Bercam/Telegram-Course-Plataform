# ADR 0002 — TDLib como cliente Telegram

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

O requisito é importar vídeos que já existem em grupos/canais dos quais a conta do usuário participa. Bot API não é adequada como mecanismo geral para varrer histórico preexistente.

## Decisão

Usar TDLib como cliente de conta de usuário, encapsulada por um adaptador Java. Não usar Bot API como motor principal.

## Consequências

**Positivas**
- Acesso ao histórico disponível à conta.
- API oficial de cliente Telegram.
- Binding Java/JNI disponível.
- Gerenciamento de rede e armazenamento local pela TDLib.

**Negativas e riscos**
- Exige autenticação da conta.
- Exige distribuição/carregamento da biblioteca nativa.
- Diretório de sessão é sensível.
- Compatibilidade nativa deve ser validada por SO/arquitetura.

## Validação pendente

Realizar spike antes da implementação de produto. Avaliar Java JNI primeiro; considerar interface JSON da TDLib se a distribuição JNI for excessivamente difícil.
