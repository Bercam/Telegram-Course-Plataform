# Exportação de cursos

A página de cursos oferece Sincronizar, Baixar curso e Remover no menu de três pontos de cada cartão.

## Estruturas do ZIP

- **Numeradas por título:** arquivos na raiz com nomes em ordem da playlist, como `001 - Introdução.mp4`.
- **Pastas por tópicos:** `Módulo/Tópico/001 - Introdução.mp4`; valores não informados recebem pastas padrão.

Todas as aulas importadas são incluídas. A exportação reutiliza mídia local quando disponível; para mídia remota, baixa cada aula do Telegram de forma sequencial e autorizada. Erros interrompem a geração e são exibidos no diálogo.

## Acompanhamento e limites

A exportação roda em segundo plano e a interface mostra o número de aulas processadas. O arquivo é preparado em disco temporário; os vídeos não são carregados inteiros em memória nem recomprimidos em alta intensidade. O backend aceita uma exportação ativa e até duas aguardando. A fila cheia retorna erro legível.

Os jobs ficam em memória e não retomam após reiniciar o backend. O ZIP concluído fica disponível por uma hora após a conclusão. Arquivos temporários antigos são limpos quando o backend inicia.

Endpoints usados pelo frontend:

- `POST /api/v1/courses/{courseId}/exports` com `structure: NUMBERED | TOPIC_FOLDERS`.
- `GET /api/v1/courses/exports/{jobId}` para estado e progresso.
- `GET /api/v1/courses/exports/{jobId}/download` para baixar o ZIP pronto.

A playlist lateral do player expande o grupo do episódio atual, centraliza a aula selecionada e mantém sua seção expandida enquanto esse episódio estiver ativo.
