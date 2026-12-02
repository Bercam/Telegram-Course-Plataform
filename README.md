# 📺 Telegram Course Platform

> Plataforma educacional local-first que transforma grupos e canais autorizados do Telegram em uma biblioteca de cursos com experiência completa de streaming: cursos organizados na Home, player de vídeo com suporte a HTTP Range (seek), playlist lateral, download sob demanda e persistência automática de progresso.

---

## 🚀 Inicialização Rápida (1 Clique)

Para facilitar a execução sem precisar abrir múltiplos terminais manualmente, o projeto inclui executáveis de inicialização rápida para Windows:

### Opção 1: Arquivo Batch (Executável Windows)
Dê um duplo clique no arquivo:
```text
start.bat
```
*Este executável:*
1. Inicia o **Backend Spring Boot** em uma janela de comando na porta `8080`.
   O inicializador aponta o armazenamento de vídeos para `media-storage/` na raiz do projeto, mesmo que o backend rode com `backend/` como diretório atual.
2. Inicia o **Frontend Angular** em uma janela de comando na porta `4200`.
3. Aguarda os serviços subirem e **abre automaticamente a interface no seu navegador padrão**.

### Opção 2: PowerShell
Caso prefira o terminal PowerShell:
```powershell
.\start.ps1
```

### Para Encerrar a Aplicação
Basta fechar as duas janelas de comando abertas ou executar com duplo clique:
```text
stop.bat
```

---

## 🖥️ Como Acessar a Interface

Assim que a aplicação for iniciada:
- **Interface Web:** [http://localhost:4200](http://localhost:4200)
- **Backend API REST:** [http://127.0.0.1:8080/api/v1](http://127.0.0.1:8080/api/v1)
- **Health Check:** [http://127.0.0.1:8080/actuator/health](http://127.0.0.1:8080/actuator/health)

---

## 🛠️ Inicialização Manual (Passo a Passo)

Caso queira executar os serviços individualmente via terminal:

### 1. Pré-requisitos
- **Java 25** instalado e configurado no PATH (`java -version`).
- **Maven** instalado (`mvn -version`) ou usar `./mvnw`.
- **Node.js v18+** e npm instalados (`node -v` e `npm -v`).
- **PostgreSQL** em execução na porta `5432` ou `5433` (ou via Docker: `docker compose up -d`).

### 2. Configurar Variáveis de Ambiente
Verifique o arquivo `.env` na raiz do projeto com suas credenciais do Telegram (obtidas em [my.telegram.org](https://my.telegram.org)):
```env
TELEGRAM_API_ID=seu_api_id
TELEGRAM_API_HASH=seu_api_hash
```

### 3. Iniciar o Backend
Abra um terminal na pasta do projeto:
```bash
cd backend
mvn spring-boot:run
```
O backend compilará e iniciará escutando em `http://127.0.0.1:8080`. As migrações do banco (Flyway) são executadas automaticamente.

### 4. Iniciar o Frontend
Abra um segundo terminal na pasta do projeto:
```bash
cd frontend
npm install   # apenas na primeira vez
npm start
```
O servidor de desenvolvimento do Angular iniciará em `http://localhost:4200`.

---

## 📖 Guia de Uso da Aplicação

### 1º Passo: Conectar sua Conta Telegram
1. Ao abrir [http://localhost:4200](http://localhost:4200), clique no botão **"✈ Telegram"** no canto superior direito.
2. Digite seu número de telefone com código do país (ex: `+5511999999999`) e clique em **"Enviar Código"**.
3. O Telegram enviará um código de verificação para o seu aplicativo Telegram. Digite o código recebido no modal e clique em **"Confirmar Código"**.
4. *(Se sua conta tiver 2FA)*: Será solicitada a sua senha de nuvem. Digite e confirme.
5. Pronto! O status no topo da página mudará para **"Conectado"** (verde).

### 2º Passo: Adicionar Grupos/Canais como Cursos
1. Com o Telegram conectado, o modal exibirá a lista dos seus grupos e canais disponíveis.
2. Localize o canal de estudo desejado e clique em **"+ Adicionar Curso"**.
3. O sistema importará os metadados do canal e iniciará a sincronização assíncrona das mensagens que contêm vídeo.

### 3º Passo: Assistir às Aulas
1. Na página inicial (**Home**), você verá os cartões dos cursos adicionados com:
   - Quantidade total de aulas e aulas já concluídas.
   - Barra de progresso percentual.
   - Status de sincronização (`COMPLETED`, `SYNCING`).
2. Clique em **"▶ Acessar"** em qualquer curso.
3. A tela do **Player** será aberta com:
   - **Vídeo Player HTML5**: streaming com suporte a seeking (avanço e retrocesso sem travamentos via HTTP Range).
   - **Download sob demanda**: caso o vídeo ainda esteja remoto no Telegram, um card informativo permite clicar em **"Baixar Vídeo Agora"** com progresso em tempo real.
   - **Playlist lateral**: listagem de todas as aulas em ordem cronológica, duração, status de mídia e indicação da aula ativa.

### 4º Passo: Retomada Automática do Progresso
- Enquanto você assiste a um vídeo, a aplicação salva a posição a cada 5 segundos de forma não obstrutiva.
- Se você pausar o vídeo, trocar de aula ou fechar a aba/navegador, o progresso é persistido imediatamente (`flush`).
- Ao atingir **90%** da duração da aula, ela é automaticamente marcada como **concluída** (com checkmark verde ✓).
- Na Home, o banner **"CONTINUAR ASSISTINDO"** exibe a última aula que você estava assistindo para você retomar com apenas 1 clique exatamente de onde parou.

---

## 🏛️ Arquitetura e Decisões Técnicas

O projeto segue estritamente a metodologia **Specification-Driven Development (SDD)**:

| Camada | Tecnologia | Detalhes |
|---|---|---|
| **Arquitetura** | Monólito Modular | Módulos desacoplados: `course`, `lesson`, `media`, `progress`, `sync`, `telegram` |
| **Backend** | Java 25 + Spring Boot 3.5.x | Portas e adaptadores, sem chamada TDLib dentro de transação JPA |
| **Frontend** | Angular 22 Standalone | TypeScript strict, Signals, RxJS, streaming de vídeo nativo |
| **Integração Telegram** | TDLib nativo (TDLight Java) | Conexão como cliente de usuário real, sem depender de Bot API |
| **Streaming** | HTTP Range (RFC 9110) | Respostas `206 Partial Content`, `Content-Range`, `Accept-Ranges: bytes` |
| **Padronização de Erros** | RFC 9457 Problem Details | Formato padronizado `application/problem+json` em todas as falhas de API |
| **Persistência** | PostgreSQL + Flyway | Schema versionado, constraints de unicidade e integridade referencial |

---

## ❓ Solução de Problemas Comuns

- **Porta 8080 ou 4200 já em uso:**
  - Execute `stop.bat` com dois cliques para fechar quaisquer processos anteriores travados nessas portas.
- **Erro de conexão com o banco de dados:**
  - Por padrão, a aplicação conecta em `127.0.0.1:5433/courseplatform` (ou `5432`). Você pode ajustar a URL e credenciais no arquivo `backend/src/main/resources/application.yml` ou definindo a variável de ambiente `SPRING_DATASOURCE_URL`.
- **Credenciais do Telegram:**
  - Certifique-se de que o arquivo `.env` na raiz contém `TELEGRAM_API_ID` e `TELEGRAM_API_HASH` válidos.
- **Sessão do TDLib:**
  - Os dados da sessão local são salvos em `./.tdlib-session/`. Essa pasta é protegida e ignorada pelo Git para segurança dos seus dados pessoais.
