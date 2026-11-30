# Spec 002 — Ações do curso e exportação ZIP

- Status: Implementado; validação QA pendente
- Feature: ações do cartão e exportação de curso

## Objetivo

Organizar sincronização, remoção e exportação do curso no menu de três pontos do cartão. Permitir baixar todas as aulas em um arquivo ZIP com uma de duas estruturas escolhidas pelo usuário.

## Requisitos e critérios de aceite

- AC-1: o botão de três pontos de cada cartão abre um menu acessível com Sincronizar, Baixar curso e Remover.
- AC-2: as ações existentes de sincronização e remoção continuam chamando seus fluxos atuais.
- AC-3: Baixar curso abre uma janela que exige escolher uma estrutura antes de iniciar.
- AC-4: Estrutura numerada cria aulas na raiz do ZIP com nomes `001 - Título.ext`, seguindo a ordem da playlist.
- AC-5: Estrutura por tópicos cria pastas de módulo/tópico e aulas numeradas dentro delas; títulos ausentes recebem nomes de pasta padrão.
- AC-6: todas as aulas importadas são incluídas, inclusive as que ainda estão remotas no Telegram; nenhuma é silenciosamente ignorada.
- AC-7: exportação é assíncrona e sequencial, mostra progresso e permite baixar o ZIP quando concluída.
- AC-8: falha de Telegram, armazenamento, geração ou exportação aparece na janela e não oferece ZIP parcial como sucesso.
- AC-9: arquivos e caminhos dentro do ZIP têm nomes sanitizados; o conteúdo respeita o acesso e as restrições originais do Telegram.
- AC-10: a geração do ZIP não carrega vídeos inteiros em memória e limita o número de exportações simultâneas.

## Fora de escopo

- Remover mensagens ou conteúdos da origem Telegram.
- Exportar progresso, descrições ou metadados em documentos auxiliares.
- Retomar uma exportação interrompida após reiniciar o backend.

## Suposições

- Exportar um curso significa buscar via TDLib as aulas remotas, uma por vez, e incluí-las no ZIP.
- O arquivo ZIP temporário é local, fica disponível enquanto o backend estiver ativo e é removido após expiração.

- AC-11: ao abrir ou selecionar uma aula, a playlist expande o módulo/tópico correspondente, destaca a aula e rola para centralizá-la na área visível.
- AC-12: o módulo/tópico da aula atual não pode ser recolhido enquanto ela estiver selecionada; a lista lateral mantém área de rolagem própria.
