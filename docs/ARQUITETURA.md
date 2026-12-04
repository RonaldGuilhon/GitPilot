# Arquitetura do GitPilot

Documento técnico da adaptação do "GitFlow Manager" ao projeto real **GitPilot**, mantendo o que já
funciona e acrescentando a Fase A: documentação, editor configurável, padrão de branch configurável e
base de configuração do Gitea.

> **Regra de ouro:** nada aqui exige serviço externo para as funções básicas. O GitPilot é um app
> desktop Windows que usa o Git CLI já instalado + SQLite local. Nenhum token trafega pela aplicação.

## 1. Contexto e decisões

| Ponto do pedido original | Decisão no GitPilot | Motivo |
| --- | --- | --- |
| Java 17+ | **Java 8** | O projeto roda em JDK 8 embutido; sem migração forçada. |
| JavaFX | **JavaFX 8** (bundled no JDK 8) | Sem dependência Maven de JavaFX. |
| JGit | **Git CLI** | `GitService` já encapsula `git.exe`; reusa Git Credential Manager; sem reescrita. |
| SQLite | **SQLite JDBC** (`org.xerial:sqlite-jdbc:3.36.0.3`) | Base em `%APPDATA%\GitPilot\gitpilot.db`. |
| API REST do Gitea | **Fase B** | Fase A só persiste URL/usuário; token ficará no Windows Credential Manager. |
| GitFlow + `tipo/descricao` | **Padrão configurável** | `desenvolvedor/tipo/descricao` (padrão Gitea) **ou** `tipo/descricao`. |
| Conventional Commits | **`BranchType.withCommitPrefix`** | `feat:`, `fix:`, `hotfix:`, `docs:`, `test:`, `chore:`, `perf:`, `style:`, `refactor:`, `release:`. |
| `feature`/`bugfix` | **Alias** | `feature` → `feat`, `bugfix` → `fix`. Tipos canônicos preservados. |
| Branches permanentes | **`main` + `develop`** | Consideradas compatíveis independentemente do padrão. |
| Editor configurável | **`EditorLauncher`** | Abre pasta no editor; sem shell, sem comandos arbitrários vindos de dados. |
| Testes unitários | **Fase E** | Não há testes automatizados na base atual. |

## 2. Pacotes → camadas

```
presentation   → controller/  view/      (JavaFX; sem regra de negócio)
application    → service/                (casos de uso; orquestra Git + persistência)
domain         → model/                  (entidades, BranchType, BranchPattern, regras puras)
infrastructure → git/  repository/       (Git CLI; SQLite JDBC)  +  gitea/ (futuro)
config         → service.AppContext      (composição; AppPaths; SettingsService)
util           → util/                   (Async, UiUtils, EditorLauncher, CommitGraph, ...)
```

### Mapa atual

```
com.gitpilot
  GitPilotApp                       inicialização JavaFX; estilos; AppContext
  controller/                       MainController, abas, diálogos de settings/branch...
    MainController                  menu lateral, header, abas, atalhos, workspace com subabas
    ChangesTab HistoryTab BranchesTab TagsTab RemotesTab DashboardTab ActivityTab RefsPanel
  view/                             BranchDialog, CloneDialog, ShortcutsDialog, DiffView, ...
  service/
    AppContext                      banco, DAOs, GitService, serviços; settings
    WorkspaceService                branches/status/histórico; fila assíncrona; activity log
    RepositoryService               cadastro; detecção; root; abrir no Windows
    SettingsService                 chave/valor; padrões; Git global
    ActivityService                 log de operações
  model/                            POJOs; BranchType; BranchPattern; AppSettings
  git/                              GitService (CLI), GitResult, GitException
  repository/                       DatabaseManager; SettingsDao; RepositoryDao; ActivityLogDao
  util/                             Async; UiUtils; EditorLauncher; PopupFixer; AppPaths
```

### Interfaces para desacoplamento (roadmap)

A Fase A não renomeia tudo. Os pontos de extensão já previstos, sem reescrever o que funciona:

```java
interface GitOperations        // núcleo usado pela UI; implementada por GitService (GitServiceCli)
interface GiteaApi             // fetch/pull/push + /api/v1/*; implementada por GiteaRestClient
interface CredentialStore      // token; implementada por WindowsCredentialStore
interface ProjectRepository    // cadastro de projetos; implementada por SqliteRepositoryDao
```

Fase B implementa `GiteaApi` + `CredentialStore`; a UI continua recebendo serviços por `AppContext`.
A regra de domínio permanece testável sem JavaFX.

## 3. Diagrama de arquitetura

```mermaid
flowchart TB
  subgraph presentation["Presentation (JavaFX)"]
    App[GitPilotApp]
    MC[MainController]
    Tabs[Changes / History / Branches / Tags / Remotes / Dashboard / Activity / RefsPanel]
    Dialogs[BranchDialog / SettingsDialog / CloneDialog / ShortcutsDialog]
  end
  subgraph application["Application"]
    Ctx[AppContext]
    WS[WorkspaceService]
    RS[RepositoryService]
    SS[SettingsService]
    AS[ActivityService]
  end
  subgraph domain["Domain"]
    Model[POJOs]
    BT[BranchType + BranchPattern]
    GitFlow[main/develop + temporárias]
  end
  subgraph infrastructure["Infrastructure"]
    GS[GitService → git.exe CLI]
    DB[(SQLite gitpilot.db)]
    DAO[SettingsDao / RepositoryDao / ActivityLogDao]
    EL[EditorLauncher → editor.exe / .cmd]
    GT[Gitea REST — Fase B]
  end

  App --> MC
  MC --> Ctx
  Tabs --> WS
  Dialogs --> WS
  MC --> EL
  Ctx --> WS & RS & SS & AS
  WS --> GS
  WS --> AS
  RS --> GS
  SS --> DAO
  AS --> DAO
  DAO --> DB
  GS --> Git[(Repositório Git local + remotes)]
  GS -. autenticação .-> GCM[Git Credential Manager]
  EL --> Editor[VS Code / Notepad++ / outro]
  SS -. URL + usuário, sem token .-> GT
  GT -. token no Credential Manager .-> Gitea[Servidor Gitea]
  application --> domain
```

**Threads:** `Async` executa operações Git fora da FX Application Thread e volta com `Async.ui`.
O `WorkspaceService` serializa operações num executor dedicado e descarta respostas obsoletas.

## 4. Fluxo de inicialização

1. `GitPilotApp.start(stage)`
2. `AppContext.create()` → `DatabaseManager` (cria schema) → DAOs → `GitService` → `SettingsService.load()`
   → aplica `gitExecutable` → `WorkspaceService`.
3. Tema (`dark`/`light`) via `/css/*.css`.
4. `Scene(1360x840, mínimo 1120x720)` + `PopupFixer.watchScene` (multi-monitor).
5. `MainController` constrói sidebar/header/abas; `installShortcuts`; `initialize()`
   → recarrega projetos, restaura último repositório, `refreshAll`, `Platform` title binding.
6. Fechamento: `context.close()` fecha o banco.

## 5. Diagrama de classes (domínio + serviços)

```mermaid
classDiagram
  class AppSettings {
    +gitUserName; +gitUserEmail; +gitExecutable
    +theme; +confirmDestructive; +historyPageSize
    +defaultProjectsDir; +lastRepositoryPath
    +branchDeveloper; +branchPattern
    +editorCommand
    +giteaUrl; +giteaUser
  }
  class BranchPattern {
    <<enum>>
    DEVELOPER_TYPE_DESCRIPTION
    TYPE_DESCRIPTION
    +key; +convention; +example; +usesDeveloper
    +fromKey(key)
  }
  class BranchType {
    <<enum>>
    MAIN DEVELOP FEAT FIX HOTFIX REFACTOR TEST DOCS CHORE PERF STYLE RELEASE OTHER
    +prefix; +label; +color; +permanent
    +fromName(name); +fromCommitSubject(s)
    +buildName(developer,type,description,pattern)
    +isValid(name,pattern); +isCompliant(name,pattern)
    +slugify(text); +withCommitPrefix(type,message); +commitPrefix()
  }
  class RepositoryInfo { +id; +path; +name; +favorite; +lastOpened; +addedAt; +directory; +remote }
  class BranchInfo { +name; +remoteName; +upstream; +current; +remote; +ahead; +behind }
  class CommitInfo { +hash; +shortHash; +subject; +author; +date; +parents; +refs; +merge }
  class StatusEntry { +path; +originalPath; +indexStatus; +workTreeStatus; +untracked; +conflict }
  class RepositoryStatus { +branch; +upstream; +ahead; +behind; +detached; +entries; +conflicts }
  class RemoteInfo { +name; +url; +fetchUrl; +pushUrl }
  class TagInfo { +name; +hash; +message; +annotated }
  class DiffEntry { +path; +oldPath; +changeType }
  class ActivityLogEntry { +timestamp; +repository; +operation; +success; +details }

  class AppContext {
    +database; +repositoryDao; +settingsDao; +activityLogDao
    +gitService; +repositoryService; +settingsService; +activityService; +workspaceService
    +settings; +saveSettings(); +rememberRepository(); +rememberDeveloper(); +close()
  }
  class SettingsService { +load(); +save(); +saveLastRepository(); +saveBranchDeveloper() }
  class SettingsDao { +loadAll(); +put(key,value) }
  class RepositoryService { +add(); +remove(); +rename(); +findAll(); +touch(); +isGitRepository(); +repositoryRoot() }
  class WorkspaceService {
    +currentRepository; +branches; +status; +branchLabel; +busy; +syncLabel
    +open(); +close(); +refreshAll(); +runOperation()
  }
  class GitService {
    +setGitExecutable(); +run(); +runChecked(); +status(); +branches(); +log(); +diff*()
    +stage/unstage/discard(); +commit(); +createBranch(); +checkout(); +deleteBranch(); +renameBranch()
    +merge(); +mergeAbort(); +fetch(); +pull(); +push(); +remotes(); +tags(); +cloneRepository(); +config*()
  }
  class EditorLauncher { <<utility>> +open(directory,command); +split(command) }

  AppContext o-- WorkspaceService
  AppContext o-- SettingsService
  AppContext o-- RepositoryService
  AppContext o-- ActivityService
  AppContext o-- GitService
  SettingsService o-- SettingsDao
  WorkspaceService o-- GitService
  RepositoryService o-- GitService
  AppSettings ..> BranchPattern
  BranchType ..> BranchPattern
  WorkspaceService ..> BranchInfo
  WorkspaceService ..> RepositoryStatus
  WorkspaceService ..> RepositoryInfo
```

## 6. Modelo de dados

SQLite (`DatabaseManager`), schema criado idempotentemente. Caminhos de repositório `COLLATE NOCASE UNIQUE`.

```sql
CREATE TABLE IF NOT EXISTS repositories (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  path TEXT NOT NULL COLLATE NOCASE UNIQUE,
  name TEXT NOT NULL,
  favorite INTEGER NOT NULL DEFAULT 0,
  last_opened INTEGER NOT NULL DEFAULT 0,
  added_at INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS settings (
  key TEXT PRIMARY KEY,
  value TEXT
);

CREATE TABLE IF NOT EXISTS activity_log (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  timestamp INTEGER NOT NULL,
  repository TEXT,
  operation TEXT NOT NULL,
  success INTEGER NOT NULL,
  details TEXT
);
```

### Chaves de `settings` usadas

| Chave | Padrão | Significado |
| --- | --- | --- |
| `git.user.name` / `git.user.email` | (git global) | commits |
| `git.executable` | `git` | caminho do CLI |
| `app.projects.dir` | `~/Documents` | pasta padrão |
| `app.theme` | `dark` | `dark`/`light` |
| `app.confirm.destructive` | `true` | confirmações |
| `app.history.pageSize` | `200` | histórico |
| `app.last.repository` | `""` | restaura último |
| `app.branch.developer` | `""` | usuário no prefixo |
| `app.branch.pattern` | `developer-type-description` | `developer-type-description` \| `type-description` |
| `app.editor.command` | `""` | editor (ex.: `code`) |
| `gitea.url` | `""` | URL base Gitea (sem token) |
| `gitea.user` | `""` | usuário Gitea |

### Extensão Fase B (Gitea) — não implementado ainda

```sql
CREATE TABLE IF NOT EXISTS gitea_server (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  base_url TEXT NOT NULL UNIQUE,
  username TEXT,
  is_default INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS project_remote (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  repository_id INTEGER NOT NULL REFERENCES repositories(id) ON DELETE CASCADE,
  server_id INTEGER NOT NULL REFERENCES gitea_server(id) ON DELETE CASCADE,
  owner TEXT NOT NULL,
  repo_name TEXT NOT NULL,
  remote_name TEXT NOT NULL DEFAULT 'origin',
  UNIQUE(repository_id, server_id)
);
```

**Token nunca entra no SQLite.** Fica no Windows Credential Manager, chave `GitPilot/Gitea/<host>`.

## 7. Integração com Git

Todas as operações são `git.exe` via `ProcessBuilder`, sem shell, sem comandos arbitrários do usuário,
com timeout (`GitService`) e captura de `stdout/stderr`. `GitResult` carrega saída; `GitException`
sinaliza falha (`runChecked`). Operações pesadas fora da FX thread.

Princípios (obrigatórios pela proposta e já aplicados):

- **Nunca** `reset --hard`, `clean`, force-push ou sobrescrever local sem confirmação.
- **Descartar** só com confirmação explícita; arquivos não rastreados removidos só após aviso.
- **Checkout** verifica pendências/conflitos e avisa (`GitSafety`); **não** faz stash automático.
- **Merge** avisa conflito antes e depois; **Abortar merge** (`git merge --abort`) disponível na aba Branches.
- **Push** nunca automático; confirma; `--set-upstream` só quando necessário; pedido de merge antes no Gitea na Fase B.
- **Fetch** só atualiza refs remotas; **Pull** = fetch + merge na branch atual.
- **Remoção de projeto** não apaga arquivos no disco.
- **Logs** não expõem `Authorization`, senhas ou tokens; URLs de remote com credenciais são mascaradas.

## 8. Integração com Gitea (plano da Fase B)

Fase A entrega só `gitea.url` + `gitea.user` em `AppSettings`, chaves `gitea.*`, validação de URL
(`http/https`, sem barra final) e aviso de que token vai no Credential Manager.

Fase B (após sua validação da Fase A):

- `GiteaRestClient` com `HttpURLConnection` (Java 8) + JSON; `Authorization: token <...>`.
- `CredentialStore` / `WindowsCredentialStore`: armazenar/remover token; nunca `toString`.
- Endpoints:
  - `GET /api/v1/version`, `GET /api/v1/user`
  - `GET /api/v1/repos/search`, `GET /api/v1/repos/{owner}/{repo}`
  - `GET /api/v1/repos/{owner}/{repo}/branches`
  - `GET /api/v1/repos/{owner}/{repo}/pulls`, `POST /api/v1/repos/{owner}/{repo}/pulls`
  - `PATCH /api/v1/repos/{owner}/{repo}` com `{"private": false}` → tornar público
    (inverso com `true`). Exige dono/admin e token com `write:repository` (`repository` em versões antigas);
    organização pode responder `422` se restringir a mudança a owners. Visibilidade é propriedade
    **do servidor**, não do Git local; confirmar explicitamente antes de expor código.
- Tela **Gitea** + seção em Configurações; **testar conexão**; listar repositórios/branches/PRs; criar PR quando houver permissão.
- O remoto Git continua via CLI; a API só complementa.
- Falhas de rede mostram mensagem clara; **funções básicas não dependem da API**.

## 9. Editor configurável (Fase A)

- `app.editor.command`, campo em **Configurações → Editor de código**, com `...` para localizar `.exe/.cmd`.
- Exemplos: `code`, `notepad++`, `"C:\Program Files\Microsoft VS Code\Code.exe"`.
- `EditorLauncher.open(directory, command)`:
  - tokeniza respeitando aspas; **nenhum comando arbitrário**; sem interpolação shell;
  - marcador `{path}` opcional; senão pasta no final;
  - `ProcessBuilder` com `directory` = repo; `start()` não bloqueia;
  - no Windows, `cmd.exe /c` **fallback** só para atalhos `.cmd` (ex.: `code.cmd`), com argumentos fixos e pasta entre aspas;
  - pasta inexistente → erro claro; comando vazio → erro claro.
- UI: botão **Editor** no header, item **Abrir no editor** no menu da lista, atalho `Ctrl + Shift + E`.
- Sem editor configurado → aviso + abre **Configurações**. Nenhum comando vem de arquivos/remotos.

## 10. Padrão de nomes de branches (Fase A)

`BranchPattern` + `BranchType`. Preferência `app.branch.pattern`. Configurações → Branches → **Padrão de nome**.

### Formato `desenvolvedor/tipo/descricao` (padrão Gitea/empresa)

```
<desenvolvedor>/<tipo>/<descricao>
```

Exemplo: `rsimplicio/feat/relatorio-rejeito-mensal-attrition`. Desenvolvedor preenchido com
`app.branch.developer` ou `user.name`, slugificado e lembrado (`rememberDeveloper`).

### Formato `tipo/descricao`

```
<tipo>/<descricao>
```

Exemplo: `feat/consulta-etiqueta`. Campo desenvolvedor desabilitado; usuário não entra no nome.

### Tipos canônicos (temporárias)

`feat`, `fix`, `hotfix`, `refactor`, `test`, `docs`, `chore`, `perf`, `style`, `release`.
Alias `feature`→`feat`, `bugfix`→`fix`. `main`/`develop` permanentes e sempre válidas.
Descrição normalizada: minúsculas, sem acentos, espaços→`-`, removendo inválidos (`slugify`).
Validação antes de criar (`isValid`); prévia em tempo real; coluna **Padrão**; rename pede confirmação se fora da convenção.
Mensagens de commit usam **Conventional Commits**, independentemente do padrão de branch.

## 11. Segurança e regras obrigatórias

1. Nunca reset hard / clean / force-push automático.
2. Nunca sobrescrever alterações locais sem confirmação; nunca stash automático.
3. Verificar árvore suja e conflitos antes de trocar de branch (`GitSafety.confirmCheckout`); avisar/confirmar.
4. Confirmação em toda operação potencialmente destrutiva (respeita `app.confirm.destructive`).
5. Conflitos Git exibidos; merge abortável; verificar pendências antes de merge (`GitSafety.confirmMerge`).
6. **Nenhum token** em SQLite/log/nota/export; auth via **Git Credential Manager**; Gitea usa **Windows Credential Manager**.
7. **Nenhum comando arbitrário** recebido de entradas/dados; Git usa `ProcessBuilder` com args fixos; editor usa `ProcessBuilder`, sem interpolação shell; `cmd.exe /c` só fallback fixo para `.cmd`.
8. Remoção de projeto não apaga arquivos.
9. Funções básicas offline.

## 12. Assincronia

`Async.run` / `Async.ui`; `WorkspaceService` executor serial; `busyProperty` ("Processando...");
clone com progresso e cancelamento; `Platform.runLater` para UI. Nada bloqueia a FX Application Thread.

## 13. Build, execução e empacotamento Windows

```powershell
Remove-Item -Recurse -Force target\classes
mvn -q -DskipTests package      # target\GitPilot.jar
java -Xmx1024m -Dfile.encoding=UTF-8 -jar target\GitPilot.jar
.\GitPilot.bat
```

- **Requisitos:** Java 8 + Git for Windows no `PATH` (ou `git.executable`).
- **JDK 8 embutido**; sem módulos, sem JavaFX Maven; UTF-8.
- **Instalador Windows (futuro Fase E):** `jpackage` exige Java 14+; com Java 8 usar Launch4j/Inno Setup sobre `target/GitPilot.jar`.
- **Testes (futuro Fase E):** JUnit4/5 + `mvn test`, focando `BranchType`, `BranchPattern`, `EditorLauncher.split`, segurança, regras Git.

## 14. Fases adaptadas

- **Fase 1 (layout/domínio):** `MainController`, `ChangesTab`, `HistoryTab`, `BranchType`, GitFlow. ✅
- **Fase 1 visual / Fase 2 layout:** tema Escuro/Claro; workspace com subabas `Referências`/`Commits`/`Alterações`; `RefsPanel` com LOCAL/REMOTE/TAGS lado a lado; `Ctrl+1..6`. ✅
- **Fase A (esta entrega):** documentação de arquitetura; **editor configurável**; **padrão de branch
  configurável** (`desenvolvedor/tipo/descricao` | `tipo/descricao`); **base Gitea** sem token. ✅
- **Fase B — Gitea:** `gitea`, `GiteaRestClient`, `CredentialStore`, `GiteaSettings`, PRs. ⏭
- **Fase C — Padronização adicional:** tipos habilitáveis; prefixos customizáveis. ⏭
- **Fase D — Segurança:** revisão de confirmações, checagens pré-checkout/merge. ⏭
- **Fase E — Qualidade:** testes, logs em arquivo, instalador. ⏭

## 15. O que NÃO foi feito nesta fase

- **Sem JGit / sem Java 17.**
- **Sem `git flow` CLI** externo; fluxo modelado com branches Git normais.
- **Sem integração Gitea funcional** (só settings). **Sem token** ainda.
- **Sem testes automatizados** ainda (Fase E).
- Nome do app permanece **GitPilot** (não "GitFlow Manager").
