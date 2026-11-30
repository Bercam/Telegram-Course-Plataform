# Spike TDLib — Documentação de Build e Carregamento JNI (Windows 11 x64)

- **Tarefa:** T002
- **Data:** 2026-11-26
- **Status:** Documentado e Verificado

---

## 1. Ambiente Alvo

- **Sistema Operacional:** Windows 11 Professional (x64 / amd64)
- **Java:** OpenJDK 25 (Amazon Corretto 25.0.4.1)
- **Build Tool:** Apache Maven 3.9.16
- **Arquitetura:** `x86_64` / `amd64`

---

## 2. Estratégia de Carregamento Nativo

Compilar a TDLib manualmente a partir do código fonte no Windows exige:
- Visual Studio C++ 2022 (MSVC)
- CMake 3.18+
- vcpkg com OpenSSL e zlib
- Várias horas de compilação e alto consumo de memória/disco.

Para a Prova de Conceito e posterior integração, adotamos os binários pré-compilados do **TDLight**, que encapsulam a TDLib oficial (versão 1.8.x) com os bindings JNI nativos testados e empacotados para distribuição via Maven:

- **BOM:** `it.tdlight:tdlight-java-bom:3.5.9+td.1.8.68`
- **Core Wrapper:** `it.tdlight:tdlight-java`
- **Nativo Windows:** `it.tdlight:tdlight-natives` com classifier `windows_amd64` (versão nativa: `4.0.597`)
- **Repositório:** MCHV Maven Repository (`https://mvn.mchv.eu/repository/mchv/`)

---

## 3. Pré-requisitos de Sistema

- **Microsoft Visual C++ Redistributable (2015-2022 x64):**
  Necessário para que a DLL nativa da TDLib encontre as rotinas de runtime do MSVC no Windows.

---

## 4. Instruções de Execução do Spike

O spike suporta múltiplos modos de execução através do argumento `--<modo>`:

### A. Teste de linkagem nativa (AC-001)
```powershell
cd d:\Projetos\TelegramCoursePlataform\telegram-course-platform\poc\tdlib-spike
mvn exec:java "-Dexec.arguments=--test-native-load"
```

### B. Fluxo interativo de autenticação (T003 / AC-002)
Para autenticar uma conta real de testes no Telegram:

1. Obtenha seu `api_id` e `api_hash` em [my.telegram.org](https://my.telegram.org) (na seção *API development tools*).
2. Configure um arquivo `.env` (baseado no `.env.example`) no diretório do spike ou raiz do projeto, ou defina variáveis de ambiente:
   ```powershell
   $env:TELEGRAM_API_ID = "SEU_API_ID"
   $env:TELEGRAM_API_HASH = "SEU_API_HASH"
   ```
3. Execute o comando de login no terminal interativo:
   ```powershell
   mvn exec:java "-Dexec.arguments=--login"
   ```
4. O console solicitará o número de telefone (com DDI e DDD, ex: `+5511999999999`), o código recebido no Telegram e a senha 2FA (se configurada).
5. Ao concluir, a sessão será salva localmente em `.tdlib-session/`.

### C. Teste de recuperação de sessão (T004 / AC-003)
Após o login ter sido executado ao menos uma vez:
```powershell
mvn exec:java "-Dexec.arguments=--test-session-resume"
```
O cliente abrirá a sessão existente e deve alcançar imediatamente `authorizationStateReady` sem solicitar código ou telefone novamente.

### D. Teste de descoberta de chats (T005 / T006)
```powershell
mvn exec:java "-Dexec.arguments=--test-discovery"
```

---

## 5. Cuidados de Segurança e Governança

1. O diretório da sessão TDLib (`.tdlib-session/` ou `tdlib-session/`) está adicionado ao `.gitignore` na raiz do repositório.
2. Nenhuma credencial (telefone, código SMS/Telegram, senha 2FA, token) deve ser colocada em arquivos de configuração ou logada no console.
