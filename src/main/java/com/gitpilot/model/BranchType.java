package com.gitpilot.model;

import java.util.Locale;

/**
 * Tipos de branch do padrão Git Flow e convenções modernas.
 * Também concentra a montagem do nome recomendado: tipo/numero-descricao.
 */
public enum BranchType {

    MAIN("main", "Código estável de produção", "Branch permanente: representa o código em produção.", "#4caf50", true),
    DEVELOP("develop", "Integração de funcionalidades", "Branch permanente: base de integração do desenvolvimento.", "#5c6bc0", true),
    FEATURE("feature", "Nova funcionalidade", "Branch temporária: desenvolvimento de uma nova funcionalidade.", "#4c8bf5", false),
    BUGFIX("bugfix", "Correção de defeito", "Branch temporária: correção de um bug não crítico.", "#e0a030", false),
    HOTFIX("hotfix", "Correção urgente", "Branch temporária: correção imediata em produção.", "#f2545b", false),
    RELEASE("release", "Preparação de versão", "Branch temporária: preparação e validação de uma versão.", "#26a69a", false),
    SUPPORT("support", "Manutenção de versão antiga", "Branch temporária: manutenção de uma versão já publicada.", "#8d6e63", false),
    REFACTOR("refactor", "Refatoração", "Branch temporária: melhoria estrutural sem mudar o comportamento.", "#ab47bc", false),
    TEST("test", "Testes", "Branch temporária: implementação ou ajuste de testes.", "#29b6f6", false),
    DOCS("docs", "Documentação", "Branch temporária: alterações em documentação.", "#66bb6a", false),
    CHORE("chore", "Manutenção", "Branch temporária: tarefas técnicas e de manutenção.", "#78909c", false),
    PERF("perf", "Desempenho", "Branch temporária: melhorias de desempenho.", "#ff7043", false),
    OTHER("", "Outro / sem padrão", "Branch que não segue nenhum prefixo conhecido.", "#9aa0a6", false);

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

    public boolean isIdentified() {
        return this != OTHER;
    }

    /** Identifica o tipo pelo prefixo, ignorando o nome do remoto (origin/, upstream/). */
    public static BranchType fromName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return OTHER;
        }
        String[] parts = name.trim().split("/");
        for (String part : parts) {
            String candidate = part.toLowerCase(Locale.ROOT);
            for (BranchType type : values()) {
                if (type != OTHER && type.prefix.equals(candidate)) {
                    return type;
                }
            }
        }
        return OTHER;
    }

    /** Monta o nome recomendado: tipo/numero-chamado-descricao. */
    public static String buildName(BranchType type, String ticket, String description) {
        if (type == null) {
            return "";
        }
        if (type.permanent) {
            return type.prefix;
        }
        String slug = slugify(description);
        if (slug.isEmpty()) {
            return "";
        }
        String number = slugifyTicket(ticket);
        return number.isEmpty()
                ? type.prefix + "/" + slug
                : type.prefix + "/" + number + "-" + slug;
    }

    /** Transforma a descrição em um segmento seguro para nome de branch. */
    public static String slugify(String value) {
        if (value == null) {
            return "";
        }
        String plain = java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        plain = plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]+", "-");
        return plain.replaceAll("-{2,}", "-").replaceAll("^-+|-+$", "");
    }

    private static String slugifyTicket(String value) {
        if (value == null) {
            return "";
        }
        String plain = java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return plain.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9-]+", "");
    }
}
