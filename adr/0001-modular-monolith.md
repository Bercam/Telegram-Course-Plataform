# ADR 0001 — Monólito modular

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

O MVP é pessoal, local-first e possui poucos domínios. Microsserviços aumentariam custo operacional, configuração e observabilidade sem benefício comprovado.

## Decisão

Implementar backend como monólito modular Spring Boot, separando Telegram, Course, Lesson, Progress, Media e Sync por domínio.

## Consequências

**Positivas**
- Desenvolvimento e execução simples.
- Transações locais quando necessárias.
- Menor custo de infraestrutura.
- Possibilidade de extrair módulos no futuro.

**Negativas**
- Deploy e runtime compartilhados.
- Disciplina de modularidade é necessária para evitar acoplamento.
