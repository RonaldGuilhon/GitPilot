# GitPilot

Gerenciador Git desktop local (Windows), inspirado em GitHub Desktop, Sourcetree e GitKraken.
Todas as operações usam o Git CLI instalado no computador — nenhum dado é enviado para a nuvem.

## Primeiros passos

1. Instale o **Java 8** e o **Git for Windows**, com `java` e `git` no `PATH`.
2. Compile com `mvn package` (ou use o JAR já gerado em `target/GitPilot.jar`).
3. Execute `GitPilot.bat` ou:

   ```powershell
   java -Xmx1024m -Dfile.encoding=UTF-8 -jar target\GitPilot.jar
   ```

Na primeira execução a tela inicial oferece duas opções:

- **Adicionar repositório existente** — escolha a pasta de um repositório Git local.
- **Clonar repositório remoto** — informe a URL e escolha a pasta de destino pelo botão **Escolher...**
  (ou digite o caminho). Ao preencher a URL, o GitPilot sugere uma subpasta com o nome do projeto.

O último repositório aberto é restaurado automaticamente na próxima execução.

## O que você pode fazer

| Área | Ações principais |
| --- | --- |
| **Cabeçalho** | Trocar de branch, Fetch, Pull, Push, abrir no editor, abrir a pasta, atualizar |
| **Repositório** | Espaço de trabalho com subabas **Referências** (LOCAL / REMOTE / TAGS lado a lado), **Commits** (grafo/detalhes/diff) e **Alterações** (arquivos/diff/commit) para reduzir poluição visual |
| **Alterações e commit** | Na subaba **Alterações**: marcar arquivos por checkbox, ver diff, preparar/despreparar, descartar e criar commit com `Ctrl + Enter`. **Preparar e commitar** marca + prepara + commita numa ação; **Preparar tudo** marca todos; **Despreparar tudo** desmarca todos |
| **Grafo de commits** | Refs (branches/tags), hash, tipo, mensagem, autor e data relativa; filtrar, comparar commits e ver diff |
| **Branches** | Criar, alternar, mesclar, renomear, excluir e abortar merge com conflito. Também disponível no menu da branch em **Referências** |
| **Tags** | Criar tags anotadas ou leves, fazer checkout, excluir |
| **Remotes** | Adicionar, editar URL e remover |
| **Atividade** | Consultar o registro de operações realizadas, com filtro por texto |
| **Dashboard** | Indicadores e lista dos últimos projetos e commits |

## Atalhos de teclado

Pressione **F1** dentro do aplicativo para abrir a ajuda completa.

| Atalho | Ação |
| --- | --- |
| `Ctrl + F` | Buscar repositório (ou filtrar Atividade/commits, conforme a aba) |
| `Ctrl + Shift + A` | Adicionar repositório existente |
| `Ctrl + Shift + C` | Clonar repositório |
| `Ctrl + N` | Nova branch guiada |
| `Ctrl + Shift + E` | Abrir repositório no editor configurado |
| `F5` | Atualizar status, branches e histórico |
| `Ctrl + Shift + F` | Fetch |
| `Ctrl + Shift + P` | Pull |
| `Ctrl + P` | Push |
| `Ctrl + Enter` | Criar commit |
| `Ctrl + T` | Alternar tema claro/escuro |
| `Ctrl + ,` | Configurações |
| `Ctrl + 1` … `Ctrl + 6` | Alternar entre as abas |
| `F1` | Ajuda com atalhos |

Dica: as branches e tags da lateral aceitam duplo clique para alternar de branch. O campo de
mensagem de commit fica sempre visível na parte inferior da subaba **Alterações**.

## Histórico de commits (estilo Gitea + grafo do VS Code)

O espaço de trabalho **Repositório**, na subaba **Commits**, mostra, para cada commit:

- **Grafo** colorido: cada cor é uma linha de desenvolvimento, os pontos são commits e as
  linhas ligam cada commit ao seu pai (inclusive merges).
- **Hash** abreviado (clique para copiar o hash completo).
- **Mensagem** com selo do tipo (`feat`, `fix`, `refactor`, ...) e as **refs** em selos:
  `HEAD`, branches locais, branches remotas e tags. O nó do topo da branch atual recebe um halo.
- **Autor** e **Atualizado** em data relativa (`agora`, `há 5 min`, `ontem`, `há 3 dias`).
- No topo, **Sua branch: nome · N commits desde main/develop**. Os commits exclusivos da sua
  branch ficam destacados na tabela, mostrando exatamente onde ela atua (como no grafo do VS Code).
- Painel lateral com hash completo, autor/e-mail, data relativa e absoluta, branch e mensagem completa.

Use o campo no topo para filtrar por hash, mensagem, autor ou branch (sem acentos). `Ctrl + F`
foca esse campo quando o painel Repositório está ativo. Também é possível comparar dois commits e
abrir o diff completo ou o diff de um arquivo.

## Convenção de branches

O botão **Nova branch guiada** (aba Branches) monta e valida o nome automaticamente. O **formato** é
configurável em **Configurações → Branches → Padrão de nome da branch**:

**Padrão Gitea da empresa (padrão):** `desenvolvedor/tipo/descricao`
```
rsimplicio/feat/relatorio-rejeito-mensal-attrition
ronald/fix/consulta-etiqueta
ronald/refactor/relatorio-fpy
```
**Formato simplificado:** `tipo/descricao`
```
feat/relatorio-rejeito-mensal-attrition
fix/consulta-etiqueta
refactor/relatorio-fpy
```

- **Desenvolvedor:** no primeiro formato, preenchido com **Configurações → Usuário para branches
  (Gitea)** (ou nome do Git), slugificado e lembrado. No segundo formato, o campo não é usado.
- **Tipo:** lista; descrição de cada tipo ao passar o mouse. Alias `feature`→`feat`, `bugfix`→`fix`.
- **Descrição:** normalizada automaticamente (minúsculas, sem acentos, espaços→`-`, inválidos removidos).

O diálogo mostra uma **prévia** e **valida** o nome conforme o padrão configurado; o botão só é
habilitado com nome válido.

| Tipo | Significado | Quando usar |
| --- | --- | --- |
| `feat` | Feature | Criar uma nova funcionalidade |
| `fix` | Fix | Corrigir um erro ou defeito |
| `hotfix` | Hotfix | Corrigir problema urgente em produção |
| `refactor` | Refactoring | Melhorar estrutura sem alterar comportamento |
| `test` | Test | Criar ou modificar testes |
| `docs` | Documentation | Alterar documentação |
| `chore` | Chore | Tarefas técnicas e manutenção |
| `perf` | Performance | Melhorar desempenho |
| `style` | Style | Ajustes de formatação e estilo |
| `release` | Release | Preparar versão para publicação |

`main` e `develop` são branches **permanentes** e não usam esse prefixo. As demais são temporárias.

A tabela de branches mostra a **categoria** colorida, o tipo local/remoto e uma coluna **Padrão**
que aponta branches fora da convenção **configurada**. Branches remotas como `origin/rsimplicio/fix/x`
(ou `origin/fix/x` no formato simplificado) também são reconhecidas. Renomear uma branch fora do
padrão pede confirmação.

## Mensagens de commit

A subaba **Alterações** do **Repositório** tem um seletor **Tipo do commit**,
sugerido automaticamente a partir da branch ativa (`rsimplicio/fix/x` sugere `fix`). Escreva apenas
a descrição: o GitPilot aplica o prefixo no formato Conventional Commits.

```
feat: adiciona filtro por período no relatório
fix: corrige cálculo do FPY
refactor: simplifica consulta de etiquetas
perf: otimiza carregamento das ordens
docs: atualiza documentação da aplicação
```

Se você já digitar um prefixo (por exemplo `fix: ...`), ele é mantido. Escolha **Sem prefixo**
para mensagens especiais, como merges.

## Fluxo completo: nova branch + commit

1. Abra o repositório (último projeto é restaurado automaticamente).
2. Crie a branch sem sair do **Repositório**: botão **+** em **Referências**, `Ctrl + N`, ou **Branches** (`Ctrl + 3`) → **Nova branch guiada**.
3. No padrão configurado, confira o **desenvolvedor** (preenchido automaticamente) quando aplicável,
   escolha o **tipo** e digite a **descrição**. A prévia mostra o nome, que é validado antes de
   habilitar o botão. Exemplo: `rsimplicio/feat/relatorio-rejeito-mensal-attrition`
   (ou `feat/relatorio-rejeito-mensal-attrition` no formato simplificado).
4. Deixe **Alternar para a branch após criar** marcado e clique em **Criar branch**.
5. Faça as alterações no código.
6. Na subaba **Alterações** do **Repositório** (`Ctrl + 1`), marque o checkbox dos arquivos desejados e
   clique em **Preparar selecionados** (ou **Preparar tudo**).
7. Confira o **Tipo do commit** (já sugerido pela branch) e escreva apenas a descrição no campo
   de mensagem: `adiciona filtro por período no relatório`.
8. Clique em **Criar commit** ou pressione `Ctrl + Enter`. O GitPilot salva:
   `feat: adiciona filtro por período no relatório`.
   Atalho único: **Preparar e commitar** marca os arquivos selecionados, prepara e commita sem ir a outra tela.
9. Confira no grafo da subaba **Commits** do **Repositório** (`Ctrl + 1`): refs, hash, tipo, mensagem, autor e data relativa.
10. Para publicar, use **Push** (`Ctrl + P`). O push nunca é automático.

## Configurações

Em **Configurações** você ajusta:

- **Git e projetos:** nome/e-mail do Git, diretório padrão dos projetos, caminho do executável `git`.
- **Branches:** usuário usado nas branches (Gitea), **padrão de nome**
  (`desenvolvedor/tipo/descricao` ou `tipo/descricao`).
- **Editor de código:** comando para abrir o projeto (ex.: `code`, `notepad++` ou o caminho completo
  do `.exe`; aceita argumentos e `{path}`). Botão **Editor**, menu **Abrir no editor**, `Ctrl + Shift + E`.
- **Gitea:** URL base do servidor e usuário. **Sem token nesta fase**; o token virá no Windows
  Credential Manager na próxima fase, nunca em texto puro no SQLite.
- **Interface:** tema (Escuro ou Claro), tamanho do histórico, confirmação para operações destrutivas.

O tema selecionado é aplicado ao salvar. Também é possível alternar rapidamente por `Ctrl + T`.

Os dados (`gitpilot.db`), preferências e registro de atividades ficam em `%APPDATA%\GitPilot`.
Para começar do zero, apague essa pasta.

## Arquitetura

Documentação técnica completa: **[docs/ARQUITETURA.md](docs/ARQUITETURA.md)** — camadas,
diagramas de classe/arquitetura, modelo de dados, integração Git CLI + Gitea, segurança, fases.

## Segurança

- Nenhum arquivo é excluído automaticamente; operações destrutivas pedem confirmação.
- Nunca `reset --hard`, `clean`, force-push ou sobrescrita local sem confirmação; verifica árvore suja e conflitos antes de trocar de branch; **nunca stash automático**.
- O Push nunca é executado automaticamente.
- A aplicação não armazena senhas ou tokens: a autenticação Git fica a cargo do Git Credential Manager;
  o token Gitea ficará no Windows Credential Manager (nunca no SQLite); nada é exposto em logs.
- Nenhum comando arbitrário vindo de dados; Git e editor são executados com `ProcessBuilder`, sem interpolação shell; `cmd.exe /c` só como fallback fixo para `.cmd`.

## Solução de problemas

- `java` ou `git` não reconhecido: instale os programas e verifique o `PATH`.
- Se o Git estiver em local não padrão, configure o caminho em **Configurações**.
- Para ver mensagens de erro de inicialização, execute o `.bat` pelo Prompt de Comando.
