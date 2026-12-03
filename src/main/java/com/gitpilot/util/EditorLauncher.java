package com.gitpilot.util;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Abre a pasta de um repositório no editor configurado pelo usuário.
 *
 * <p>O comando é tratado como texto simples: cada palavra vira um argumento.
 * Use aspas para caminhos com espaços. O marcador {@code {path}} é opcional;
 * sem ele, a pasta é acrescentada ao final. Exemplos: {@code code},
 * {@code "C:\Program Files\Microsoft VS Code\Code.exe"} ou
 * {@code notepad++ {path}}.</p>
 */
public final class EditorLauncher {

    private EditorLauncher() {
    }

    /** Executa o editor sem bloquear a interface. */
    public static void open(File directory, String command) {
        if (directory == null || !directory.isDirectory()) {
            throw new IllegalArgumentException("A pasta do repositório não existe mais.");
        }
        List<String> parts = split(command);
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("Nenhum editor configurado.");
        }

        final String path = directory.getAbsolutePath();
        List<String> argv = new ArrayList<>();
        List<Integer> pathArguments = new ArrayList<>();
        boolean hasPlaceholder = false;
        for (String part : parts) {
            if (part.contains("{path}")) {
                hasPlaceholder = true;
                argv.add(part.replace("{path}", path));
                pathArguments.add(argv.size() - 1);
            } else {
                argv.add(part);
            }
        }
        if (!hasPlaceholder) {
            argv.add(path);
            pathArguments.add(argv.size() - 1);
        }

        try {
            start(argv, directory);
        } catch (IOException first) {
            // No Windows, atalhos como "code" são arquivos .cmd e precisam do cmd.exe.
            if (isWindows() && needsShell(argv.get(0))) {
                List<String> fallback = new ArrayList<>();
                fallback.add("cmd.exe");
                fallback.add("/c");
                for (int i = 0; i < argv.size(); i++) {
                    String argument = argv.get(i);
                    fallback.add(pathArguments.contains(i) ? quote(argument) : argument);
                }
                try {
                    start(fallback, directory);
                    return;
                } catch (IOException ignored) {
                    // Reporta a falha original, que é mais informativa.
                }
            }
            throw new IllegalStateException("Não foi possível abrir o editor '"
                    + parts.get(0) + "': " + first.getMessage(), first);
        }
    }

    private static void start(List<String> argv, File directory) throws IOException {
        new ProcessBuilder(argv).directory(directory).start();
    }

    private static String quote(String value) {
        return '"' + value + '"';
    }

    private static boolean isWindows() {
        String os = System.getProperty("os.name");
        return os != null && os.toLowerCase().contains("win");
    }

    /** Indica se o comando precisa ser interpretado pelo cmd.exe. */
    private static boolean needsShell(String value) {
        String lower = value.toLowerCase();
        return lower.endsWith(".cmd") || lower.endsWith(".bat")
                || (value.indexOf('\\') < 0 && value.indexOf('/') < 0);
    }

    /** Divide um comando respeitando aspas duplas. */
    public static List<String> split(String command) {
        List<String> parts = new ArrayList<>();
        if (command == null) {
            return parts;
        }
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (Character.isWhitespace(c) && !quoted) {
                if (current.length() > 0) {
                    parts.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            parts.add(current.toString());
        }
        return parts;
    }
}
