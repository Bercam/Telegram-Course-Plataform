# ADR 0003 — Java como stack principal, sem Python no MVP

- **Status:** Aceito
- **Data:** 2026-11-26

## Contexto

A aplicação já utiliza Java/Spring Boot. TDLib oferece binding Java/JNI. Introduzir Python para automações de importação ou integração criaria outra runtime, processo, contrato e operação.

## Decisão

Manter integração, sincronização, importação, downloads e regras de negócio em Java. Não criar serviço ou scripts Python como dependência do MVP.

## Consequências

**Positivas**
- Menos tecnologias e ambientes.
- Menor superfície operacional.
- Tipos e contratos centralizados.
- Testes e observabilidade em um runtime.

**Reavaliação**

Python pode ser considerado futuramente para tarefa isolada de processamento de dados se houver benefício concreto e mensurável, sem mover a integração crítica do Telegram.
