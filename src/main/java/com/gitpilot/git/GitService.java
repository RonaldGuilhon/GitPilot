package com.gitpilot.git;

import com.gitpilot.model.BranchInfo;
import com.gitpilot.model.CommitInfo;
import com.gitpilot.model.DiffEntry;
import com.gitpilot.model.RemoteInfo;
import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.model.StatusEntry;
import com.gitpilot.model.TagInfo;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Servico central de integracao com o Git CLI.
 * Todos os comandos sao executados via ProcessBuilder com argumentos separados
 * (nunca concatenados em uma linha de shell), evitando injecao de comandos.
 */
public class GitService {

    private static final char FIELD = '\u001f';
    private static final char RECORD = '\u001e';
    private static final String LOG_FORMAT =
            "%H%x1f%h%x1f%an%x1f%ae%x1f%aI%x1f%P%x1f%s%x1f%b%x1f%D%x1e";
    private static final String REF_FORMAT =
            "%(refname)%1f%(refname:short)%1f%(objectname:short)%1f%(upstream:short)%1f%(HEAD)"
                    + "%1f%(committerdate:iso-strict)%1f%(contents:subject)%1e";
    private static final String TAG_FORMAT =
            "%(refname:short)%1f%(objecttype)%1f%(objectname:short)%1f%(subject)%1f%(taggername)%1e";

    private volatile String gitExecutable = "git";

    public void setGitExecutable(String executable) {
        this.gitExecutable = (executable == null || executable.trim().isEmpty())
                ? "git" : executable.trim();
    }

    public String getGitExecutable() {
        return gitExecutable;
    }

    // ------------------------------------------------------------------
    // Execucao
    // ------------------------------------------------------------------

    public GitResult run(File directory, String... args) {
        return run(directory, Arrays.asList(args));
    }

    public GitResult run(File directory, List<String> args) {
        List<String> command = buildCommand(directory, args);
        Process process = start(directory, command);

        final String[] out = new String[1];
        final String[] err = new String[1];
        Thread outReader = new Thread(new StreamReader(process.getInputStream(), out));
        Thread errReader = new Thread(new StreamReader(process.getErrorStream(), err));
        outReader.start();
        errReader.start();

        int exit;
        try {
            exit = process.waitFor();
            outReader.join();
            errReader.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroy();
            throw new GitException("Execucao do Git interrompida.", e);
        }
        return new GitResult(command, exit, out[0], err[0]);
    }

    /**
     * Executa o Git entregando cada linha da saida a um ouvinte enquanto o processo roda,
     * permitindo exibir progresso em tempo real. O processo iniciado e publicado em
     * {@code processRef} para que a interface possa cancelar a operacao.
     */
    public GitResult runStreaming(File directory, List<String> args, LineListener listener,
            AtomicReference<Process> processRef) {
        List<String> command = buildCommand(directory, args);
        Process process = start(directory, command);
        if (processRef != null) {
            processRef.set(process);
        }

        StreamPump outPump = new StreamPump(process.getInputStream(), listener);
        StreamPump errPump = new StreamPump(process.getErrorStream(), listener);
        Thread outThread = new Thread(outPump, "gitpilot-stdout");
        Thread errThread = new Thread(errPump, "gitpilot-stderr");
        outThread.start();
        errThread.start();

        int exit;
        try {
            exit = process.waitFor();
            outThread.join();
            errThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroy();
            throw new GitException("Execucao do Git interrompida.", e);
        }
        return new GitResult(command, exit, outPump.text(), errPump.text());
    }

    /** Executa e lanca GitException caso o Git retorne erro. */
    public GitResult runChecked(File directory, String operation, String... args) {
        GitResult result = run(directory, args);
        if (!result.isSuccess()) {
            String detail = result.message();
            if (detail.isEmpty()) {
                detail = "codigo de saida " + result.getExitCode();
            }
            throw new GitException(operation + " falhou: " + detail, result);
        }
        return result;
    }

    private List<String> buildCommand(File directory, List<String> args) {
        List<String> command = new ArrayList<>();
        command.add(gitExecutable);
        if (directory != null) {
            command.add("-C");
            command.add(directory.getAbsolutePath());
        }
        command.add("-c");
        command.add("core.quotepath=false");
        command.add("-c");
        command.add("color.ui=false");
        command.addAll(args);
        return command;
    }

    private Process start(File directory, List<String> command) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            if (directory != null && directory.isDirectory()) {
                builder.directory(directory);
            }
            builder.environment().put("GIT_TERMINAL_PROMPT", "0");
            builder.environment().put("GCM_INTERACTIVE", "auto");
            return builder.start();
        } catch (IOException e) {
            throw new GitException("Não foi possível executar o Git ('" + gitExecutable
                    + "'): " + e.getMessage(), e);
        }
    }

    public String gitVersion() {
        return run(null, "--version").getStdout().trim();
    }

    public boolean isRepository(File directory) {
        if (directory == null || !directory.isDirectory()) {
            return false;
        }
        // Detecta também repositórios cuja pasta de trabalho e o diretório corrente
        GitResult r = run(directory, "rev-parse", "--is-inside-work-tree");
        if (r.isSuccess() && "true".equals(r.getStdout().trim())) {
            return true;
        }
        GitResult bare = run(directory, "rev-parse", "--is-bare-repository");
        return bare.isSuccess() && "true".equals(bare.getStdout().trim());
    }

    public File repositoryRoot(File directory) {
        GitResult r = run(directory, "rev-parse", "--show-toplevel");
        if (r.isSuccess() && !r.getStdout().trim().isEmpty()) {
            return new File(r.getStdout().trim());
        }
        return directory;
    }

    // ------------------------------------------------------------------
    // Status
    // ------------------------------------------------------------------

    public RepositoryStatus status(File directory) {
        GitResult result = run(directory, "status", "--porcelain", "--branch", "-uall");
        if (!result.isSuccess()) {
            throw new GitException("Não foi possível ler o status: " + result.message(), result);
        }
        RepositoryStatus status = new RepositoryStatus();
        for (String line : result.getStdout().split("\\r?\\n")) {
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("## ")) {
                parseBranchHeader(line.substring(3), status);
            } else if (line.length() >= 3) {
                char index = line.charAt(0);
                char work = line.charAt(1);
                String rest = line.substring(3);
                String path = rest;
                String original = null;
                int arrow = rest.indexOf(" -> ");
                if (arrow >= 0) {
                    original = rest.substring(0, arrow);
                    path = rest.substring(arrow + 4);
                }
                status.getEntries().add(new StatusEntry(path, original, index, work));
            }
        }
        return status;
    }

    private void parseBranchHeader(String header, RepositoryStatus status) {
        if (header.startsWith("HEAD (no branch)")) {
            status.setDetached(true);
            status.setBranch("HEAD");
            return;
        }
        if (header.startsWith("No commits yet on ")) {
            status.setBranch(header.substring("No commits yet on ".length()).trim());
            return;
        }
        if (header.startsWith("Initial commit on ")) {
            status.setBranch(header.substring("Initial commit on ".length()).trim());
            return;
        }
        int track = header.indexOf("...");
        int bracket = header.indexOf(" [");
        if (track >= 0) {
            status.setBranch(header.substring(0, track));
            String upstream = bracket >= 0 ? header.substring(track + 3, bracket) : header.substring(track + 3);
            status.setUpstream(upstream.trim());
        } else {
            status.setBranch(bracket >= 0 ? header.substring(0, bracket) : header);
        }
        if (bracket >= 0) {
            String meta = header.substring(bracket + 2).replace("]", "");
            for (String part : meta.split(",")) {
                String p = part.trim();
                if (p.startsWith("ahead ")) {
                    status.setAhead(parseInt(p.substring(6)));
                } else if (p.startsWith("behind ")) {
                    status.setBehind(parseInt(p.substring(7)));
                } else if (p.startsWith("gone")) {
                    status.setUpstream("");
                }
            }
        }
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------
    // Branches / Tags / Remotes
    // ------------------------------------------------------------------

    public List<BranchInfo> branches(File directory) {
        GitResult result = run(directory, "for-each-ref",
                "--format=" + REF_FORMAT, "refs/heads", "refs/remotes");
        if (!result.isSuccess()) {
            throw new GitException("Não foi possível listar branches: " + result.message(), result);
        }
        List<BranchInfo> list = new ArrayList<>();
        for (String record : splitRecords(result.getStdout())) {
            String[] f = splitFields(record);
            if (f.length < 7) {
                continue;
            }
            String fullRef = f[0];
            boolean remote = fullRef.startsWith("refs/remotes/");
            if (remote && fullRef.endsWith("/HEAD")) {
                continue;
            }
            BranchInfo b = new BranchInfo();
            b.setName(f[1]);
            b.setRemote(remote);
            b.setLastCommitHash(f[2]);
            b.setUpstream(f[3]);
            b.setCurrent("*".equals(f[4]));
            b.setLastCommitDate(f[5]);
            b.setLastCommitSubject(f[6]);
            b.setAhead(-1);
            b.setBehind(-1);
            list.add(b);
        }
        list.sort((a, c) -> {
            if (a.isCurrent() != c.isCurrent()) {
                return a.isCurrent() ? -1 : 1;
            }
            if (a.isRemote() != c.isRemote()) {
                return a.isRemote() ? 1 : -1;
            }
            return a.getName().compareToIgnoreCase(c.getName());
        });
        // Sincronização apenas da branch atual
        RepositoryStatus status = status(directory);
        for (BranchInfo b : list) {
            if (b.isCurrent()) {
                b.setAhead(status.getAhead());
                b.setBehind(status.getBehind());
            }
        }
        return list;
    }

    public List<TagInfo> tags(File directory) {
        GitResult result = run(directory, "for-each-ref", "--format=" + TAG_FORMAT,
                "--sort=-creatordate", "refs/tags");
        if (!result.isSuccess()) {
            throw new GitException("Não foi possível listar tags: " + result.message(), result);
        }
        List<TagInfo> list = new ArrayList<>();
        for (String record : splitRecords(result.getStdout())) {
            String[] f = splitFields(record);
            if (f.length < 5) {
                continue;
            }
            TagInfo t = new TagInfo();
            t.setName(f[0]);
            t.setType(f[1]);
            t.setTargetHash(f[2]);
            t.setSubject(f[3]);
            t.setTagger(f[4]);
            list.add(t);
        }
        return list;
    }

    public List<RemoteInfo> remotes(File directory) {
        GitResult result = run(directory, "remote", "-v");
        if (!result.isSuccess()) {
            throw new GitException("Não foi possível listar remotes: " + result.message(), result);
        }
        List<RemoteInfo> list = new ArrayList<>();
        for (String line : result.getStdout().split("\\r?\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            if (parts.length < 3) {
                continue;
            }
            String name = parts[0];
            String url = parts[1];
            boolean push = line.contains("(push)");
            RemoteInfo info = findRemote(list, name);
            if (info == null) {
                info = new RemoteInfo(name, "", "");
                list.add(info);
            }
            if (push) {
                info.setPushUrl(url);
            } else {
                info.setFetchUrl(url);
            }
        }
        for (RemoteInfo r : list) {
            if (r.getPushUrl().isEmpty()) {
                r.setPushUrl(r.getFetchUrl());
            }
        }
        return list;
    }

    private RemoteInfo findRemote(List<RemoteInfo> list, String name) {
        for (RemoteInfo r : list) {
            if (r.getName().equals(name)) {
                return r;
            }
        }
        return null;
    }

    public String defaultRemote(File directory) {
        List<RemoteInfo> list = remotes(directory);
        for (RemoteInfo r : list) {
            if ("origin".equals(r.getName())) {
                return "origin";
            }
        }
        return list.isEmpty() ? "" : list.get(0).getName();
    }

    // ------------------------------------------------------------------
    // Histórico
    // ------------------------------------------------------------------

    public List<CommitInfo> log(File directory, int maxCount) {
        return log(directory, null, maxCount);
    }

    public List<CommitInfo> log(File directory, String ref, int maxCount) {
        List<String> args = new ArrayList<>();
        args.add("log");
        args.add("--max-count=" + maxCount);
        // Garante que nenhum pai apareça antes dos filhos, requisito do grafo do histórico.
        args.add("--date-order");
        args.add("--date=iso-strict");
        args.add("--pretty=format:" + LOG_FORMAT);
        if (ref != null && !ref.isEmpty()) {
            args.add(ref);
        }
        GitResult result = run(directory, args);
        if (!result.isSuccess()) {
            String err = result.message();
            // Repositório sem nenhum commit ainda: retorna vazio em vez de erro
            if (err.contains("does not have any commits") || err.contains("unknown revision")) {
                return new ArrayList<>();
            }
            throw new GitException("Não foi possível ler o histórico: " + err, result);
        }
        List<CommitInfo> commits = new ArrayList<>();
        for (String record : splitRecords(result.getStdout())) {
            if (record.trim().isEmpty()) {
                continue;
            }
            CommitInfo c = parseCommit(record);
            if (c != null) {
                commits.add(c);
            }
        }
        return commits;
    }

    private CommitInfo parseCommit(String record) {
        String[] f = splitFields(record);
        if (f.length < 8) {
            return null;
        }
        CommitInfo c = new CommitInfo();
        c.setHash(f[0]);
        c.setShortHash(f[1]);
        c.setAuthor(f[2]);
        c.setEmail(f[3]);
        c.setDate(f[4]);
        if (!f[5].trim().isEmpty()) {
            for (String p : f[5].trim().split(" ")) {
                c.getParents().add(p);
            }
        }
        c.setSubject(f[6]);
        c.setBody(f[7]);
        if (f.length > 8) {
            c.setDecorations(f[8]);
        }
        return c;
    }

    public List<DiffEntry> commitFiles(File directory, CommitInfo commit) {
        GitResult result;
        if (commit.isMerge()) {
            result = run(directory, "diff", "--name-status", "-M",
                    commit.getHash() + "^1", commit.getHash());
        } else {
            result = run(directory, "diff-tree", "--no-commit-id", "--name-status",
                    "-r", "-M", "--root", commit.getHash());
        }
        if (!result.isSuccess()) {
            throw new GitException("Não foi possível listar arquivos do commit: " + result.message(), result);
        }
        List<DiffEntry> entries = new ArrayList<>();
        for (String line : result.getStdout().split("\\r?\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] parts = line.split("\t");
            if (parts.length == 2) {
                entries.add(new DiffEntry(parts[0], parts[1], null));
            } else if (parts.length >= 3) {
                entries.add(new DiffEntry(parts[0], parts[2], parts[1]));
            }
        }
        return entries;
    }

    // ------------------------------------------------------------------
    // Diffs
    // ------------------------------------------------------------------

    public String diffWorking(File directory, StatusEntry entry) {
        String path = entry.getPath();
        if (entry.isUntracked()) {
            return synthesizeUntrackedDiff(new File(directory, path));
        }
        if (entry.isStaged() && !entry.isModifiedInWorkTree()) {
            return run(directory, "diff", "--cached", "--no-color", "--", path).getStdout();
        }
        String out = run(directory, "diff", "--no-color", "--", path).getStdout();
        if (out.trim().isEmpty() && entry.isStaged()) {
            out = run(directory, "diff", "--cached", "--no-color", "--", path).getStdout();
        }
        return out;
    }

    public String diffWorkingAll(File directory, boolean staged) {
        if (staged) {
            return run(directory, "diff", "--cached", "--no-color").getStdout();
        }
        return run(directory, "diff", "--no-color").getStdout();
    }

    public String diffCommit(File directory, CommitInfo commit) {
        if (commit.isMerge()) {
            return run(directory, "diff", "--no-color", commit.getHash() + "^1", commit.getHash()).getStdout();
        }
        return run(directory, "show", "--no-color", "--format=", commit.getHash()).getStdout();
    }

    public String diffCommitFile(File directory, CommitInfo commit, String path) {
        if (commit.isMerge()) {
            return run(directory, "diff", "--no-color", commit.getHash() + "^1",
                    commit.getHash(), "--", path).getStdout();
        }
        return run(directory, "show", "--no-color", "--format=", commit.getHash(),
                "--", path).getStdout();
    }

    public String diffBetween(File directory, String from, String to) {
        return run(directory, "diff", "--no-color", from, to).getStdout();
    }

    private String synthesizeUntrackedDiff(File file) {
        if (!file.isFile()) {
            return "";
        }
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            for (byte b : bytes) {
                if (b == 0) {
                    return "Arquivo binario novo: " + file.getPath();
                }
            }
            String content = new String(bytes, StandardCharsets.UTF_8);
            StringBuilder sb = new StringBuilder();
            sb.append("Novo arquivo: ").append(file.getName()).append(System.lineSeparator());
            int lines = 0;
            for (String line : content.split("\\r?\\n", -1)) {
                sb.append("+").append(line).append(System.lineSeparator());
                if (++lines >= 2000) {
                    sb.append("... (conteudo truncado)");
                    break;
                }
            }
            return sb.toString();
        } catch (IOException e) {
            return "Não foi possível ler o arquivo: " + e.getMessage();
        }
    }

    // ------------------------------------------------------------------
    // Stage / Unstage / Descarte
    // ------------------------------------------------------------------

    public void stage(File directory, List<String> paths) {
        if (paths.isEmpty()) {
            return;
        }
        List<String> args = new ArrayList<>();
        args.add("add");
        args.add("--");
        args.addAll(paths);
        runChecked(directory, "Stage", args.toArray(new String[0]));
    }

    public void stageAll(File directory) {
        runChecked(directory, "Stage de todas as alterações", "add", "-A");
    }

    public void unstage(File directory, List<String> paths) {
        if (paths.isEmpty()) {
            return;
        }
        List<String> args = new ArrayList<>();
        args.add("reset");
        args.add("-q");
        args.add("HEAD");
        args.add("--");
        args.addAll(paths);
        GitResult r = run(directory, args);
        if (!r.isSuccess() && !hasCommits(directory)) {
            // Em repositório sem commits o reset HEAD falha: remove do index
            List<String> rm = new ArrayList<>();
            rm.add("rm");
            rm.add("--cached");
            rm.add("-r");
            rm.add("-q");
            rm.add("--");
            rm.addAll(paths);
            run(directory, rm);
            return;
        }
        if (!r.isSuccess()) {
            throw new GitException("Unstage falhou: " + r.message(), r);
        }
    }

    public void unstageAll(File directory) {
        if (hasCommits(directory)) {
            runChecked(directory, "Unstage de tudo", "reset", "-q", "HEAD");
        } else {
            run(directory, "rm", "--cached", "-r", "-q", "--", ".");
        }
    }

    /** Descarta alterações em arquivos rastreados. Nunca exclui arquivos não rastreados. */
    public void discard(File directory, List<StatusEntry> entries) {
        List<String> restore = new ArrayList<>();
        List<String> unstage = new ArrayList<>();
        for (StatusEntry e : entries) {
            if (e.isUntracked()) {
                continue; // segurança: nunca remove arquivo não rastreado
            }
            if (e.isStaged()) {
                unstage.add(e.getPath());
            }
            if (e.isModifiedInWorkTree()) {
                restore.add(e.getPath());
            }
        }
        if (!unstage.isEmpty()) {
            unstage(directory, unstage);
        }
        if (!restore.isEmpty()) {
            List<String> args = new ArrayList<>();
            args.add("checkout");
            args.add("--");
            args.addAll(restore);
            runChecked(directory, "Descarte de alterações", args.toArray(new String[0]));
        }
    }

    // ------------------------------------------------------------------
    // Commit
    // ------------------------------------------------------------------

    public boolean hasCommits(File directory) {
        return run(directory, "rev-parse", "--verify", "-q", "HEAD").isSuccess();
    }

    public void commit(File directory, String message) {
        runChecked(directory, "Commit", "commit", "-m", message);
    }

    // ------------------------------------------------------------------
    // Branches (operações)
    // ------------------------------------------------------------------

    public void createBranch(File directory, String name, boolean checkout, String startPoint) {
        if (checkout) {
            if (startPoint == null || startPoint.isEmpty()) {
                runChecked(directory, "Criação de branch", "checkout", "-b", name);
            } else {
                runChecked(directory, "Criação de branch", "checkout", "-b", name, startPoint);
            }
        } else {
            if (startPoint == null || startPoint.isEmpty()) {
                runChecked(directory, "Criação de branch", "branch", name);
            } else {
                runChecked(directory, "Criação de branch", "branch", name, startPoint);
            }
        }
    }

    public void checkout(File directory, String ref) {
        runChecked(directory, "Checkout", "checkout", ref);
    }

    public void deleteBranch(File directory, String name, boolean force) {
        runChecked(directory, "Exclusão de branch",
                "branch", force ? "-D" : "-d", name);
    }

    public void renameBranch(File directory, String oldName, String newName) {
        runChecked(directory, "Renomeação de branch", "branch", "-m", oldName, newName);
    }

    public void merge(File directory, String branch) {
        runChecked(directory, "Merge", "merge", "--no-edit", branch);
    }

    public void mergeAbort(File directory) {
        runChecked(directory, "Abortar merge", "merge", "--abort");
    }

    // ------------------------------------------------------------------
    // Sincronização
    // ------------------------------------------------------------------

    public void fetch(File directory, String remote) {
        if (remote == null || remote.isEmpty()) {
            runChecked(directory, "Fetch", "fetch", "--all", "--prune");
        } else {
            runChecked(directory, "Fetch", "fetch", "--prune", remote);
        }
    }

    public void pull(File directory) {
        runChecked(directory, "Pull", "pull", "--no-edit");
    }

    public void push(File directory, String remote, String branch, boolean setUpstream) {
        if (remote == null || remote.isEmpty()) {
            runChecked(directory, "Push", "push");
            return;
        }
        if (branch == null || branch.isEmpty()) {
            runChecked(directory, "Push", "push", remote);
            return;
        }
        if (setUpstream) {
            runChecked(directory, "Push", "push", "-u", remote, branch);
        } else {
            runChecked(directory, "Push", "push", remote, branch);
        }
    }

    // ------------------------------------------------------------------
    // Remotes (operações)
    // ------------------------------------------------------------------

    public void addRemote(File directory, String name, String url) {
        runChecked(directory, "Adicao de remote", "remote", "add", name, url);
    }

    public void removeRemote(File directory, String name) {
        runChecked(directory, "Remocao de remote", "remote", "remove", name);
    }

    public void setRemoteUrl(File directory, String name, String url) {
        runChecked(directory, "Alteração de URL do remote", "remote", "set-url", name, url);
    }

    // ------------------------------------------------------------------
    // Tags (operações)
    // ------------------------------------------------------------------

    public void createTag(File directory, String name, String message, String commitRef) {
        List<String> args = new ArrayList<>();
        args.add("tag");
        if (message != null && !message.trim().isEmpty()) {
            args.add("-a");
            args.add(name);
            args.add("-m");
            args.add(message);
        } else {
            args.add(name);
        }
        if (commitRef != null && !commitRef.isEmpty()) {
            args.add(commitRef);
        }
        runChecked(directory, "Criação de tag", args.toArray(new String[0]));
    }

    public void deleteTag(File directory, String name) {
        runChecked(directory, "Exclusão de tag", "tag", "-d", name);
    }

    // ------------------------------------------------------------------
    // Clone
    // ------------------------------------------------------------------

    /**
     * Clona um repositorio remoto informando cada linha da saida (progresso) ao ouvinte
     * e publicando o processo em {@code processRef} para permitir cancelamento.
     */
    public GitResult cloneRepository(String url, File target, LineListener listener,
            AtomicReference<Process> processRef) {
        List<String> args = new ArrayList<>();
        args.add("clone");
        args.add("--progress");
        args.add(url);
        if (target != null) {
            args.add(target.getAbsolutePath());
        }
        GitResult result = runStreaming(null, args, listener, processRef);
        if (!result.isSuccess()) {
            String detail = result.message();
            if (detail.isEmpty()) {
                detail = "codigo de saida " + result.getExitCode();
            }
            throw new GitException("Clone falhou: " + detail, result);
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Configuração
    // ------------------------------------------------------------------

    public String configGet(File directory, String key) {
        GitResult r = run(directory, "config", "--get", key);
        return r.isSuccess() ? r.getStdout().trim() : "";
    }

    public void configSetGlobal(String key, String value) {
        runChecked(null, "Configuração do Git", "config", "--global", key, value);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** Recebe cada linha da saida de um processo Git em execucao (progresso em tempo real). */
    public interface LineListener {
        void onLine(String line);
    }

    private String[] splitRecords(String output) {
        String cleaned = output.replace("\r\n", "\n");
        return cleaned.split(String.valueOf(RECORD));
    }

    private String[] splitFields(String record) {
        String[] fields = record.split(String.valueOf(FIELD), -1);
        // O git separa os registros de --pretty=format com uma quebra de linha, que fica
        // no inicio do primeiro campo (hash, nome da ref ou da tag) de cada registro.
        if (fields.length > 0) {
            fields[0] = fields[0].trim();
        }
        return fields;
    }

    /** Lê um stream em UTF-8 dentro de uma thread (evita deadlock do pipe). */
    private static final class StreamReader implements Runnable {
        private final InputStream in;
        private final String[] target;

        StreamReader(InputStream in, String[] target) {
            this.in = in;
            this.target = target;
        }

        @Override
        public void run() {
            try {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int read;
                while ((read = in.read(chunk)) != -1) {
                    buffer.write(chunk, 0, read);
                }
                target[0] = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                target[0] = "";
            }
        }
    }

    /**
     * Le um stream em UTF-8 entregando cada linha ao ouvinte, acumulando tambem o texto
     * completo. Quebras de linha (\n) e retorno de carro (\r, usado pelo progresso do Git)
     * encerram uma linha.
     */
    private static final class StreamPump implements Runnable {
        private final InputStream in;
        private final LineListener listener;
        private final StringBuilder full = new StringBuilder();

        StreamPump(InputStream in, LineListener listener) {
            this.in = in;
            this.listener = listener;
        }

        @Override
        public void run() {
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                StringBuilder line = new StringBuilder();
                int c;
                while ((c = reader.read()) != -1) {
                    char ch = (char) c;
                    if (ch == '\n' || ch == '\r') {
                        emit(line);
                    } else {
                        line.append(ch);
                    }
                }
                emit(line);
            } catch (IOException e) {
                // Saida incompleta: o resultado final indicara o erro do processo.
            }
        }

        private void emit(StringBuilder line) {
            if (line.length() == 0) {
                return;
            }
            String text = line.toString();
            line.setLength(0);
            full.append(text).append('\n');
            if (listener != null) {
                listener.onLine(text);
            }
        }

        String text() {
            return full.toString();
        }
    }
}
