# Plan 005 — Teclas de controle de mídia no player

- **Status:** Implementado; validação registrada em [validation-report.md](./validation-report.md)
- **Spec:** [spec.md](./spec.md)

## Abordagem

Registrar as ações `nexttrack` e `previoustrack` via `navigator.mediaSession`, além de tratar `MediaTrackNext` e `MediaTrackPrevious` no listener de teclado já existente. Ambos delegam aos métodos de navegação do player.

Ignorar eventos `keydown` marcados como repetição pelo navegador (`event.repeat`), para que segurar Espaço não alterne reprodução/pausa várias vezes.

Quando o vídeo está focado ou incluído no elemento em tela cheia, deixar o controle nativo do navegador interpretar Espaço; o atalho global não deve alternar play/pause nesse caso.

Voltar reinicia o elemento de vídeo acima de três segundos; caso contrário seleciona a aula anterior, se disponível. O estado da Media Session acompanha reprodução/pausa e seus handlers são liberados ao destruir o componente.

## Impacto

- Apenas o componente Angular do player; sem alteração de API, domínio ou banco.
- Navegadores sem Media Session continuam atendendo os eventos de teclado suportados.
- Os handlers são registrados defensivamente para navegadores que não suportem as ações.

## Verificação

- Build de produção do frontend.
- Revisão dos critérios AC-001 a AC-004 e `git diff --check`.
