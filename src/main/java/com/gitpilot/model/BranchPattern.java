package com.gitpilot.model;

/**
 * Formato usado para montar o nome das novas branches.
 *
 * <p>O padrão da empresa continua sendo o primeiro. O segundo atende projetos
 * que preferem o formato simplificado {@code tipo/descricao}.</p>
 */
public enum BranchPattern {

    DEVELOPER_TYPE_DESCRIPTION(
            "developer-type-description",
            "Desenvolvedor / tipo / descrição",
            "desenvolvedor/tipo/descricao",
            "rsimplicio/feat/consulta-etiqueta",
            true),

    TYPE_DESCRIPTION(
            "type-description",
            "Tipo / descrição",
            "tipo/descricao",
            "feat/consulta-etiqueta",
            false);

    /** Formato usado quando ainda não há preferência salva. */
    public static final String DEFAULT_KEY = DEVELOPER_TYPE_DESCRIPTION.key;

    private final String key;
    private final String label;
    private final String convention;
    private final String example;
    private final boolean usesDeveloper;

    BranchPattern(String key, String label, String convention, String example, boolean usesDeveloper) {
        this.key = key;
        this.label = label;
        this.convention = convention;
        this.example = example;
        this.usesDeveloper = usesDeveloper;
    }

    public String getKey() {
        return key;
    }

    public String getLabel() {
        return label;
    }

    /** Exemplo legível do padrão, como {@code desenvolvedor/tipo/descricao}. */
    public String getConvention() {
        return convention;
    }

    public String getExample() {
        return example;
    }

    /** Indica se o nome começa com o usuário/desenvolvedor. */
    public boolean usesDeveloper() {
        return usesDeveloper;
    }

    /** Converte a preferência salva; valores desconhecidos usam o padrão da empresa. */
    public static BranchPattern fromKey(String key) {
        if (key != null) {
            String normalized = key.trim();
            for (BranchPattern pattern : values()) {
                if (pattern.key.equalsIgnoreCase(normalized)) {
                    return pattern;
                }
            }
        }
        return DEVELOPER_TYPE_DESCRIPTION;
    }

    @Override
    public String toString() {
        return label + "  (" + convention + ")";
    }
}
