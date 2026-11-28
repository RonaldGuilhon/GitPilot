package com.gitpilot.model;

/**
 * Uma entrada de alteração retornada por "git status --porcelain".
 * X = estado no index (staged), Y = estado na arvore de trabalho.
 */
public class StatusEntry {

    public enum Kind {
        MODIFIED("Modificado"),
        ADDED("Adicionado"),
        DELETED("Excluido"),
        UNTRACKED("Não rastreado"),
        RENAMED("Renomeado"),
        COPIED("Copiado"),
        CONFLICT("Conflito"),
        UNKNOWN("Outro");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private final String path;
    private final String originalPath;
    private final char indexStatus;
    private final char workTreeStatus;

    public StatusEntry(String path, String originalPath, char indexStatus, char workTreeStatus) {
        this.path = path;
        this.originalPath = originalPath;
        this.indexStatus = indexStatus;
        this.workTreeStatus = workTreeStatus;
    }

    public String getPath() {
        return path;
    }

    public String getOriginalPath() {
        return originalPath;
    }

    public char getIndexStatus() {
        return indexStatus;
    }

    public char getWorkTreeStatus() {
        return workTreeStatus;
    }

    public boolean isUntracked() {
        return indexStatus == '?' && workTreeStatus == '?';
    }

    public boolean isStaged() {
        return !isUntracked() && indexStatus != ' ' && indexStatus != '?';
    }

    public boolean isModifiedInWorkTree() {
        return workTreeStatus != ' ' && workTreeStatus != '?';
    }

    public boolean isConflicted() {
        return indexStatus == 'U' || workTreeStatus == 'U'
                || (indexStatus == 'A' && workTreeStatus == 'A')
                || (indexStatus == 'D' && workTreeStatus == 'D');
    }

    /** Tipo predominante para exibicao. */
    public Kind getKind() {
        if (isConflicted()) {
            return Kind.CONFLICT;
        }
        if (isUntracked()) {
            return Kind.UNTRACKED;
        }
        char c = indexStatus != ' ' && indexStatus != '?' ? indexStatus : workTreeStatus;
        switch (c) {
            case 'M':
                return Kind.MODIFIED;
            case 'A':
                return Kind.ADDED;
            case 'D':
                return Kind.DELETED;
            case 'R':
                return Kind.RENAMED;
            case 'C':
                return Kind.COPIED;
            default:
                return Kind.UNKNOWN;
        }
    }

    /** Texto usado como alvo de caminho nos comandos Git (respeita rename). */
    public String getCommandPath() {
        return path;
    }

    @Override
    public String toString() {
        return path;
    }
}
