# Progress Engine

## 1. Objetivo

Salvar de forma confiável a posição de reprodução por aula e permitir retomar o estudo em outro momento sem exigir ação manual.

## 2. Modelo de salvamento

O frontend mantém a posição corrente em memória e envia snapshots ao backend:
- intervalo padrão de 5 segundos enquanto reproduz;
- evento `pause`;
- evento `seeking`/troca de aula, quando apropriado;
- antes de navegar para outra aula;
- `visibilitychange` para `hidden`, como tentativa adicional;
- `pagehide` com `sendBeacon` como melhor esforço, não como garantia.

**Importante:** não depender do evento `beforeunload` nem assumir que `sendBeacon` sempre será entregue. A gravação periódica limita a perda máxima normal a aproximadamente cinco segundos, desconsiderando falhas de rede.

## 3. Payload

```json
{
  "positionSeconds": 620,
  "clientSequence": 38
}
```

A duração e a identidade da aula são resolvidas pelo servidor. Não confiar no valor de duração enviado pelo browser.

## 4. Regras de atualização

- Posição não pode ser negativa.
- Se duração conhecida, limitar posição a `durationSeconds`.
- Atualizar `lastWatchedAt` e `updatedAt`.
- Marcar concluída quando posição atingir 90% da duração.
- Ao atingir conclusão, manter posição final coerente.
- Não aceitar atualização antiga que faça a posição retroceder sem motivo explícito.
- Permitir seek para trás durante uma sessão; o controle de sequência deve distinguir atualização atrasada de ação legítima do usuário.

## 5. Concorrência

O MVP é single-user, mas pode haver múltiplas abas.

Implementar `clientSequence` monotônico por sessão/aba e `revision` no registro para controle otimista.

Estratégia inicial:
1. Angular gera identificador de sessão da página e sequência crescente.
2. Backend registra última sequência por sessão ou usa versão do registro.
3. Atualizações atrasadas da mesma sessão são descartadas.
4. Em conflito de revision entre abas, o servidor aplica política determinística: atualização mais recente recebida, desde que não seja sequência antiga da mesma sessão.
5. Retorno informa posição efetivamente persistida.

Evitar lógica de “sempre escolher maior posição”, pois o usuário pode buscar deliberadamente para trás.

## 6. Falha de rede

- Manter último snapshot pendente no estado da aplicação.
- Retry com backoff exponencial limitado e jitter.
- Não enviar dezenas de requisições acumuladas: manter apenas o snapshot mais recente por aula.
- Ao reconectar, enviar o snapshot mais recente.
- Se a aplicação fechar antes da entrega, a última gravação periódica continua válida.
- Exibir indicador discreto de estado: salvo/salvando/erro de sincronização.

## 7. Retomada

Na abertura do player:
1. buscar progresso da aula;
2. validar posição contra duração;
3. aguardar metadados do vídeo (`loadedmetadata`);
4. atribuir `currentTime`;
5. só iniciar reprodução automaticamente se a política do browser permitir e houver ação explícita do usuário.

“Continuar assistindo”:
1. última aula acessada não concluída, se existir;
2. caso contrário, primeira aula não concluída;
3. se todas concluídas, exibir curso concluído e permitir rever.

## 8. Agregação do curso

`progressPercentage = completedLessons / totalLessons * 100`.

Arredondar para duas casas na API. Para zero aulas, percentual é zero.

Não armazenar contadores derivados sem uma estratégia transacional clara. No MVP, calcular por consulta agregada ou atualizar projeção na mesma transação de conclusão. Priorizar consistência e simplicidade.

## 9. Testes obrigatórios

- salvar a cada intervalo;
- pausa salva imediatamente;
- troca de aula salva aula anterior;
- reload recupera posição;
- posição negativa é rejeitada;
- posição acima da duração é limitada/rejeitada conforme contrato;
- atualização duplicada é idempotente;
- atualização atrasada não sobrescreve atualização mais nova da mesma sessão;
- seek para trás é permitido;
- falha de rede mantém snapshot pendente;
- duas abas não corrompem o registro;
- conclusão ocorre no limiar definido;
- curso sem aulas não divide por zero.
