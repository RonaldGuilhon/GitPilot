package com.gitpilot.model;

import java.io.File;

/**
 * Repositório cadastrado na aplicacao.
 */
public class RepositoryInfo {

    private int id;
    private String path;
    private String name;
    private boolean favorite;
    private long lastOpened;
    private long addedAt;

    public RepositoryInfo() {
    }

    public RepositoryInfo(String path) {
        this.path = path;
        File f = new File(path);
        this.name = f.getName();
        this.addedAt = System.currentTimeMillis();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public long getLastOpened() {
        return lastOpened;
    }

    public void setLastOpened(long lastOpened) {
        this.lastOpened = lastOpened;
    }

    public long getAddedAt() {
        return addedAt;
    }

    public void setAddedAt(long addedAt) {
        this.addedAt = addedAt;
    }

    public File getDirectory() {
        return path == null ? null : new File(path);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RepositoryInfo)) {
            return false;
        }
        RepositoryInfo other = (RepositoryInfo) o;
        return path != null && path.equalsIgnoreCase(other.path);
    }

    @Override
    public int hashCode() {
        return path == null ? 0 : path.toLowerCase().hashCode();
    }

    @Override
    public String toString() {
        return name == null ? path : name;
    }
}
