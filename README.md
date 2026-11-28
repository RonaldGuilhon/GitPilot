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
- **Clonar repositório remoto** — informe a URL e a pasta de destino.

O último repositório aberto é restaurado automaticamente na próxima execução.

## O que você pode fazer

| Área | Ações principais |
| --- | --- |
| **Cabeçalho** | Trocar de branch, Fetch, Pull, Push, abrir a pasta, atualizar |
| **Alterações** | Ver diff, preparar/despreparar arquivos, descartar alterações, criar commit com `Ctrl + Enter` |
| **Histórico** | Procurar commits, comparar dois commits, ver diff completo |
| **Branches** | Criar, alternar, mesclar, renomear, excluir e abortar merge com conflito |
| **Tags** | Criar tags anotadas ou leves, fazer checkout, excluir |
| **Remotes** | Adicionar, editar URL e remover |
| **Atividade** | Consultar o registro de operações realizadas, com filtro por texto |
| **Dashboard** | Indicadores e lista dos últimos projetos e commits |

## Atalhos de teclado

Pressione **F1** dentro do aplicativo para abrir a ajuda completa.

| Atalho | Ação |
| --- | --- |
| `Ctrl + F` | Buscar repositório na lateral (ou filtrar a aba Atividade) |
| `Ctrl + Shift + A` | Adicionar repositório existente |
| `Ctrl + Shift + C` | Clonar repositório |
| `F5` | Atualizar status, branches e histórico |
| `Ctrl + Shift + F` | Fetch |
| `Ctrl + Shift + P` | Pull |
| `Ctrl + P` | Push |
| `Ctrl + Enter` | Criar commit |
| `Ctrl + T` | Alternar tema claro/escuro |
| `Ctrl + ,` | Configurações |
| `Ctrl + 1` … `Ctrl + 7` | Alternar entre as abas |
| `F1` | Ajuda com atalhos |

Dica: ao abrir a aba **Alterações**, o campo de mensagem de commit já recebe o foco.

## Convenção de branches

O botão **Nova branch guiada** (aba Branches) monta o nome automaticamente a partir de:

```
tipo/numero-chamado-descricao
```

Exemplos: `feature/123-controle-bios`, `bugfix/456-filtro-fpy`, `hotfix/789-erro-login`.
A descrição é normalizada (sem acentos, espaços viram hífens) e você pode ver o nome final antes de criar.

| Categoria | Finalidade | Tipo |
| --- | --- | --- |
| `main` | Código estável de produção | permanente |
| `develop` | Integração de novas funcionalidades | permanente |
| `feature/` | Nova funcionalidade | temporária |
| `bugfix/` | Correção de defeito | temporária |
| `hotfix/` | Correção urgente em produção | temporária |
| `release/` | Preparação de versão | temporária |
| `support/` | Manutenção de versão antiga | temporária |
| `refactor/` | Refatoração de código | temporária |
| `test/` | Testes | temporária |
| `docs/` | Documentação | temporária |
| `chore/` | Manutenção e tarefas técnicas | temporária |
| `perf/` | Melhoria de desempenho | temporária |

O GitPilot identifica o tipo pelo prefixo e destaca a categoria com cor na tabela de branches,
no seletor do cabeçalho e na legenda da aba Branches. Branches remotas como `origin/feature/123-x`
também são reconhecidas. `main` e `develop` são permanentes; as demais normalmente são temporárias.

## Configurações

Em **Configurações** você ajusta nome/e-mail do Git, diretório padrão dos projetos,
caminho do executável `git`, tema, tamanho do histórico e confirmação para operações destrutivas.
O tema também pode ser alternado instantaneamente pelo botão na lateral ou por `Ctrl + T`.

Os dados (`gitpilot.db`), preferências e registro de atividades ficam em `%APPDATA%\GitPilot`.
Para começar do zero, apague essa pasta.

## Segurança

- Nenhum arquivo é excluído automaticamente; operações destrutivas pedem confirmação.
- O Push nunca é executado automaticamente.
- A aplicação não armazena senhas ou tokens: a autenticação fica a cargo do Git Credential Manager.

## Solução de problemas

- `java` ou `git` não reconhecido: instale os programas e verifique o `PATH`.
- Se o Git estiver em local não padrão, configure o caminho em **Configurações**.
- Para ver mensagens de erro de inicialização, execute o `.bat` pelo Prompt de Comando.
