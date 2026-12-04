package com.gitpilot.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Tipos de branch da convenção usada no Gitea da empresa.
 * Nome completo: desenvolvedor/tipo/descricao.
 */
public enum BranchType {

    MAIN("main", "Main", "Branch permanente: código estável de produção.", "#4caf50", true),
    DEVELOP("develop", "Develop", "Branch permanente: integração de novas funcionalidades.", "#5c6bc0", true),

    FEAT("feat", "Feature", "Criar uma nova funcionalidade.", "#4c8bf5", false),
    FIX("fix", "Fix", "Corrigir um erro ou defeito.", "#e0a030", false),
    HOTFIX("hotfix", "Hotfix", "Corrigir um problema urgente em produção.", "#f2545b", false),
    REFACTOR("refactor", "Refactoring", "Melhorar a estrutura do código sem alterar o comportamento esperado.", "#ab47bc", false),
    TEST("test", "Test", "Criar ou modificar testes.", "#29b6f6", false),
    DOCS("docs", "Documentation", "Alterar documentação.", "#66bb6a", false),
    CHORE("chore", "Chore", "Tarefas técnicas e manutenção.", "#78909c", false),
    PERF("perf", "Performance", "Melhorar o desempenho.", "#ff7043", false),
    STYLE("style", "Style", "Ajustes de formatação e estilo do código.", "#7e57c2", false),
    RELEASE("release", "Release", "Preparar uma versão para publicação.", "#26a69a", false),

    OTHER("", "Sem prefixo", "Branch que não segue a convenção da empresa.", "#9aa0a6", false);

    private static final Pattern PATTERN_WITH_DEVELOPER = Pattern.compile(
            "^[a-z0-9][a-z0-9._-]*/[a-z]+/[a-z0-9][a-z0-9._-]*$");
    private static final Pattern PATTERN_WITHOUT_DEVELOPER = Pattern.compile(
            "^[a-z]+/[a-z0-9][a-z0-9._-]*$");
    private static final Pattern COMMIT_PREFIX = Pattern.compile(
            "^([a-z]+)(\\([^)]+\\))?!?:\\s(.*)$", Pattern.DOTALL);

    private final String prefix;
    private final String label;
    private final String description;
    private final String color;
    private final boolean permanent;

    BranchType(String prefix, String label, String description, String color, boolean permanent) {
        this.prefix = prefix;
        this.label = label;
        this.description = description;
        this.color = color;
        this.permanent = permanent;
    }

    public String getPrefix() {
        return prefix;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public String getColor() {
        return color;
    }

    public boolean isPermanent() {
        return permanent;
    }

    /** Indica se é um dos tipos permitidos na criação de branches. */
    public boolean isCreatable() {
        return !permanent && this != OTHER;
    }

    public boolean isIdentified() {
        return this != OTHER;
    }

    /** Identifica o tipo pelo prefixo, ignorando desenvolvedor e nome do remoto. */
    public static BranchType fromName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return OTHER;
        }
        String[] parts = name.trim().split("/");
        for (String part : parts) {
            String candidate = part.toLowerCase(Locale.ROOT);
            for (BranchType type : values()) {
                if (type.isIdentified() && type.prefix.equals(candidate)) {
                    return type;
                }
            }
            // Alias de branches criadas antes da adoção do padrão da empresa.
            if ("feature".equals(candidate)) {
                return FEAT;
            }
            if ("bugfix".equals(candidate)) {
                return FIX;
            }
        }
        return OTHER;
    }

    /** Monta o nome no padrão da empresa: desenvolvedor/tipo/descricao. */
    public static String buildName(String developer, BranchType type, String description) {
        return buildName(developer, type, description, BranchPattern.DEVELOPER_TYPE_DESCRIPTION);
    }

    /** Monta o nome conforme o padrão configurado pelo usuário. */
    public static String buildName(String developer, BranchType type, String description,
                                   BranchPattern pattern) {
        BranchPattern effective = pattern == null
                ? BranchPattern.DEVELOPER_TYPE_DESCRIPTION : pattern;
        String what = slugify(description);
        if (type == null || !type.isCreatable() || what.isEmpty()) {
            return "";
        }
        if (!effective.usesDeveloper()) {
            return type.prefix + "/" + what;
        }
        String who = slugify(developer);
        if (who.isEmpty()) {
            return "";
        }
        return who + "/" + type.prefix + "/" + what;
    }

    /** Valida se o nome segue exatamente o padrão desenvolvedor/tipo/descricao. */
    public static boolean isValid(String name) {
        return isValid(name, BranchPattern.DEVELOPER_TYPE_DESCRIPTION);
    }

    /** Valida o nome conforme o padrão configurado. */
    public static boolean isValid(String name, BranchPattern pattern) {
        if (name == null) {
            return false;
        }
        BranchPattern effective = pattern == null
                ? BranchPattern.DEVELOPER_TYPE_DESCRIPTION : pattern;
        Pattern regex = effective.usesDeveloper()
                ? PATTERN_WITH_DEVELOPER : PATTERN_WITHOUT_DEVELOPER;
        if (!regex.matcher(name).matches()) {
            return false;
        }
        String[] parts = name.split("/");
        int expectedParts = effective.usesDeveloper() ? 3 : 2;
        int typeIndex = effective.usesDeveloper() ? 1 : 0;
        if (parts.length != expectedParts) {
            return false;
        }
        for (BranchType type : values()) {
            if (type.isCreatable() && type.prefix.equals(parts[typeIndex])) {
                return true;
            }
        }
        return false;
    }

    /** Branch que segue o padrão da empresa ou é permanente (main/develop). */
    public static boolean isCompliant(String name) {
        return isCompliant(name, BranchPattern.DEVELOPER_TYPE_DESCRIPTION);
    }

    /** Branch que segue o padrão configurado ou é permanente (main/develop). */
    public static boolean isCompliant(String name, BranchPattern pattern) {
        if (name == null) {
            return false;
        }
        String trimmed = name.trim();
        if (isPermanentName(trimmed) || isValid(trimmed, pattern)) {
            return true;
        }
        // Branch remota: ignora o nome do remote no primeiro segmento (ex.: origin/...).
        int slash = trimmed.indexOf('/');
        if (slash > 0) {
            String withoutRemote = trimmed.substring(slash + 1);
            return isPermanentName(withoutRemote) || isValid(withoutRemote, pattern);
        }
        return false;
    }

    private static boolean isPermanentName(String name) {
        return MAIN.prefix.equals(name) || DEVELOP.prefix.equals(name);
    }

    /** Tipos disponíveis para criação (exclui permanentes e "sem padrão"). */
    public static List<BranchType> creatable() {
        List<BranchType> list = new ArrayList<>();
        for (BranchType type : values()) {
            if (type.isCreatable()) {
                list.add(type);
            }
        }
        return list;
    }

    /** Transforma texto em um segmento seguro: minúsculas, sem acentos, hífens entre palavras. */
    public static String slugify(String value) {
        if (value == null) {
            return "";
        }
        String plain = java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        plain = plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]+", "-");
        return plain.replaceAll("-{2,}", "-").replaceAll("^-+|-+$", "");
    }

    /** Prefixo usado nas mensagens de commit (Conventional Commits). */
    public String commitPrefix() {
        return isCreatable() ? prefix + ": " : "";
    }

    /** Indica se a mensagem já começa com um prefixo no padrão (ex.: "fix: "). */
    public static boolean hasCommitPrefix(String message) {
        return message != null && COMMIT_PREFIX.matcher(message).find();
    }

    /** Identifica o tipo de uma mensagem de commit (ex.: "fix: corrige FPY" -> FIX). */
    public static BranchType fromCommitSubject(String subject) {
        if (subject == null) {
            return OTHER;
        }
        java.util.regex.Matcher m = COMMIT_PREFIX.matcher(subject.trim());
        if (!m.matches()) {
            return OTHER;
        }
        for (BranchType type : values()) {
            if (type.isCreatable() && type.prefix.equals(m.group(1))) {
                return type;
            }
        }
        return OTHER;
    }

    /** Remove o prefixo do tipo para mostrar apenas a descrição do commit. */
    public static String commitDescription(String subject) {
        if (subject == null) {
            return "";
        }
        java.util.regex.Matcher m = COMMIT_PREFIX.matcher(subject.trim());
        return m.matches() && !m.group(3).trim().isEmpty() ? m.group(3).trim() : subject.trim();
    }

    /** Aplica o prefixo do tipo à mensagem, caso ela ainda não tenha um. */
    public static String withCommitPrefix(BranchType type, String message) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty() || hasCommitPrefix(text) || type == null) {
            return text;
        }
        return type.commitPrefix() + text;
    }
}
