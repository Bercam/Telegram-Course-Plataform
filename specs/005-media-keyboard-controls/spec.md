# Spec 005 — Teclas de controle de mídia no player

- **Status:** Aprovado pelo pedido de implementação do usuário
- **Tipo:** Melhoria de navegação e acessibilidade do player

## Objetivo

Permitir controlar a playlist do curso com as teclas de mídia Próximo e Voltar do teclado ou do sistema operacional.

## Critérios de aceite

- **AC-001:** A ação Próximo seleciona a aula seguinte na ordem da playlist e não passa da última.
- **AC-002:** A ação Voltar reinicia a aula atual quando a reprodução passou de três segundos; nos três primeiros segundos, seleciona a aula anterior.
- **AC-003:** Na primeira aula, Voltar reinicia a aula atual; sem vídeo carregado, as ações não causam erro.
- **AC-004:** Teclas físicas de mídia e ações expostas pela Media Session API acionam o mesmo comportamento.
- **AC-005:** Manter uma tecla de atalho pressionada não repete ações de alternância ou navegação; cada pressão física executa a ação uma única vez.
- **AC-006:** Em tela cheia ou com foco no elemento de vídeo, Espaço é tratado somente pelos controles nativos do navegador, sem alternância duplicada.

## Fora de escopo

Mudanças de API, backend, persistência ou comportamento de seek das teclas de seta.
