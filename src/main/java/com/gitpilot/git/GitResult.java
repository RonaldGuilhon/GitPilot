package com.gitpilot.git;

import java.util.ArrayList;
import java.util.List;

/**
 * Resultado bruto de um comando Git: codigo de saida, stdout e stderr.
 */
public class GitResult {

    private final int exitCode;
    private final String stdout;
    private final String stderr;
    private final List<String> command;

    public GitResult(List<String> command, int exitCode, String stdout, String stderr) {
        this.command = command == null ? new ArrayList<>() : new ArrayList<>(command);
        this.exitCode = exitCode;
        this.stdout = stdout == null ? "" : stdout;
        this.stderr = stderr == null ? "" : stderr;
    }

    public int getExitCode() {
        return exitCode;
    }

    public String getStdout() {
        return stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public List<String> getCommand() {
        return command;
    }

    public boolean isSuccess() {
        return exitCode == 0;
    }

    /** Linhas de stdout sem linhas vazias nas extremidades. */
    public List<String> stdoutLines() {
        List<String> lines = new ArrayList<>();
        String trimmed = stdout.trim();
        if (trimmed.isEmpty()) {
            return lines;
        }
        for (String line : trimmed.split("\\r?\\n")) {
            lines.add(line);
        }
        return lines;
    }

    /** Mensagem combinada para exibicao de erro. */
    public String message() {
        StringBuilder sb = new StringBuilder();
        String out = stdout.trim();
        String err = stderr.trim();
        if (!err.isEmpty()) {
            sb.append(err);
        }
        if (!out.isEmpty()) {
            if (sb.length() > 0) {
                sb.append(System.lineSeparator());
            }
            sb.append(out);
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return "GitResult{exit=" + exitCode + ", cmd=" + command + "}";
    }
}
