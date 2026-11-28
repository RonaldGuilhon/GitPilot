package com.gitpilot.model;

/**
 * Arquivo alterado em um commit (name-status).
 */
public class DiffEntry {

    private String status = "";
    private String path = "";
    private String originalPath = "";

    public DiffEntry() {
    }

    public DiffEntry(String status, String path, String originalPath) {
        this.status = status;
        this.path = path;
        this.originalPath = originalPath;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getOriginalPath() {
        return originalPath;
    }

    public void setOriginalPath(String originalPath) {
        this.originalPath = originalPath;
    }

    public String getStatusLabel() {
        if (status == null || status.isEmpty()) {
            return "";
        }
        switch (status.charAt(0)) {
            case 'A':
                return "Adicionado";
            case 'M':
                return "Modificado";
            case 'D':
                return "Excluido";
            case 'R':
                return "Renomeado";
            case 'C':
                return "Copiado";
            default:
                return status;
        }
    }

    @Override
    public String toString() {
        return path;
    }
}
