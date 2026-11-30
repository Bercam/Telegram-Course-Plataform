# Constituição do Projeto — SDD

**Versão:** 1.0.0  
**Status:** ratificada para o MVP

Esta constituição é a fonte normativa para agentes e desenvolvedores. Em caso de conflito, ela prevalece sobre planos, exemplos e convenções locais, salvo alteração explícita aprovada pelo usuário e registrada em ADR.

## 1. Produto e objetivo

Construir uma aplicação pessoal que apresente grupos/canais autorizados do Telegram como cursos. A experiência principal deve ser equivalente a uma plataforma de streaming educacional: biblioteca, continuar assistindo, player com playlist lateral e retomada precisa do progresso.

O Telegram é a origem dos conteúdos. A aplicação é responsável pela organização, experiência de consumo e progresso.

## 2. Princípios arquiteturais

1. **Simplicidade antes de distribuição:** iniciar como monólito modular; não introduzir microsserviços, broker ou infraestrutura distribuída sem requisito mensurável.
2. **Java como stack principal:** backend Java 25 e Spring Boot 3.5.x no MVP. A versão exata deve ser fixada no build e atualizada deliberadamente.
3. **Angular no frontend:** arquitetura standalone, TypeScript strict, Signals para estado local/derivado e RxJS para fluxos assíncronos.
4. **PostgreSQL como fonte de verdade:** progresso, cursos, aulas, metadados de origem e estado de sincronização são persistidos no banco.
5. **TDLib, não Bot API:** conectar uma conta Telegram autorizada por meio de TDLib. Não usar bot como mecanismo principal para recuperar histórico preexistente.
6. **Sem Python por padrão:** não adicionar outra runtime. Reavaliar somente diante de uma necessidade concreta que não seja atendida de forma simples em Java.
7. **Local-first:** o MVP deve ser fácil de executar e testar localmente, com Docker Compose para dependências.
8. **Segurança proporcional:** não implementar autenticação multiusuário no MVP local. Backend deve escutar apenas em loopback por padrão; não expor a aplicação à rede sem adicionar autenticação e proteção adequadas.
9. **Mídia sob demanda:** não baixar toda a biblioteca antecipadamente. Baixar/cachear apenas quando necessário para reprodução ou pré-carregamento explicitamente controlado.
10. **Falhas recuperáveis:** sincronização e progresso devem tolerar reinício, rede instável, repetição de eventos e requisições duplicadas.

## 3. Regras de domínio

- Um `Course` representa um grupo/canal Telegram que o usuário adicionou à biblioteca.
- Um curso possui aulas identificadas por mensagens que contêm mídia de vídeo suportada.
- A identidade externa de uma aula é composta pela origem Telegram e pelo `messageId`; não usar `fileId` como chave de negócio.
- A ordem inicial das aulas segue a ordem cronológica das mensagens, da mais antiga para a mais recente. A interface apresenta essa ordem crescente.
- O usuário pode corrigir título e ordem manualmente no futuro, mas edição manual avançada não bloqueia o MVP.
- Progresso é individual por aula e por usuário lógico local (single-user no MVP).
- A posição persistida deve ser limitada ao intervalo válido da duração do vídeo.
- Conclusão é derivada por regra explícita e configurável; valor inicial: 90% assistido.
- O servidor é a fonte de verdade do progresso. O browser pode manter uma cópia temporária para recuperação de falhas.

## 4. Qualidade e engenharia

- Clean Code, SOLID, encapsulamento e separação por domínio.
- DTOs explícitos nas fronteiras HTTP; não expor entidades JPA.
- Transações pequenas e explícitas.
- Flyway é a única fonte de versionamento do schema.
- Restrições únicas e índices devem proteger invariantes também no banco.
- Não fazer chamadas TDLib, download de arquivo ou streaming dentro de transações JPA.
- Não manter transações abertas durante operações de rede ou I/O.
- Testes unitários para regras de domínio; testes de integração com PostgreSQL real via Testcontainers para persistência.
- Testar cenários de duplicidade, concorrência, reinício e falhas de rede.
- Logs não podem conter código de autenticação, senha 2FA, API hash, chave de criptografia ou conteúdo sensível da sessão.
- Segredos e diretório de sessão não devem ser commitados.

## 5. Restrições de integração Telegram

- A aplicação só pode listar e importar chats que a conta autenticada tem permissão para acessar.
- Respeitar restrições de conteúdo, proteção de conteúdo e direitos autorais.
- Não contornar restrições de download, encaminhamento ou acesso.
- Tratar TDLib como dependência externa assíncrona, encapsulada por uma porta/adaptador.
- Atualizações TDLib devem ser processadas na ordem recebida.
- O histórico é paginado; não presumir que uma resposta contém todas as mensagens.
- `fileId` é um identificador de runtime da TDLib e pode não ser estável entre sessões/versões; persistir metadados necessários e reconciliar arquivos ao reabrir a sessão.

## 6. Política de escopo

### Dentro do MVP
- Conectar uma conta Telegram.
- Listar chats disponíveis.
- Adicionar/remover cursos a partir de chats.
- Importar histórico de vídeos e metadados.
- Sincronizar mensagens novas.
- Home com biblioteca e continuar assistindo.
- Tela do curso com playlist.
- Player de vídeo com streaming/seek.
- Progresso automático e retomada.
- Execução local documentada.

### Fora do MVP
- Multiusuário/SaaS e permissões por usuário.
- Pagamentos, assinatura e marketplace.
- Comentários, avaliações, quizzes e certificados.
- Recomendação com IA.
- Aplicativo mobile nativo.
- Microsserviços, Kafka, RabbitMQ e Kubernetes.
- Serviço Python.
- Transcodificação automática e pipeline avançado de mídia.
- Sincronização bidirecional ou envio de mensagens ao Telegram.

## 7. Definição de pronto

Uma feature só está pronta quando:
- sua spec e critérios de aceite estão aprovados;
- implementação segue o plano ou divergências foram registradas;
- testes relevantes passam;
- erros e estados vazios são tratados;
- documentação e exemplos de API foram atualizados;
- nenhuma credencial ou sessão foi adicionada ao repositório;
- QA registra evidências para cada critério de aceite.

## 8. Mudanças

Qualquer mudança em stack, limites de segurança, identidade de dados, fluxo Telegram, estratégia de mídia ou semântica do progresso exige:
1. justificativa;
2. análise de impacto;
3. aprovação do Manager e Architect;
4. ADR;
5. atualização das specs afetadas.
