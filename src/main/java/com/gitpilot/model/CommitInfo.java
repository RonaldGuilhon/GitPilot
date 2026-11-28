package com.gitpilot.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Commit do histórico.
 */
public class CommitInfo {

    private String hash = "";
    private String shortHash = "";
    private String author = "";
    private String email = "";
    private String date = "";
    private String subject = "";
    private String body = "";
    private String decorations = "";
    private final List<String> parents = new ArrayList<>();

    public String getHash() {
        return hash;
    }

    public void setHash(String hash) {
        this.hash = hash;
    }

    public String getShortHash() {
        return shortHash;
    }

    public void setShortHash(String shortHash) {
        this.shortHash = shortHash;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    /** Refs associadas ao commit no formato do git (%D), ex.: "HEAD -> main, origin/main". */
    public String getDecorations() {
        return decorations;
    }

    public void setDecorations(String decorations) {
        this.decorations = decorations == null ? "" : decorations.trim();
    }

    /** Primeira branch local associada ao commit, ignorando tags e refs remotas. */
    public String getBranch() {
        if (decorations.isEmpty()) {
            return "";
        }
        for (String part : decorations.split(",")) {
            String ref = part.trim();
            if (ref.startsWith("HEAD -> ")) {
                ref = ref.substring("HEAD -> ".length()).trim();
            }
            if (ref.isEmpty() || ref.startsWith("tag: ") || ref.endsWith("/HEAD")) {
                continue;
            }
            if (ref.startsWith("origin/") || ref.startsWith("upstream/")) {
                // Ref remota: usada apenas se não houver branch local associada.
                continue;
            }
            return ref;
        }
        for (String part : decorations.split(",")) {
            String ref = part.trim();
            if (!ref.isEmpty() && !ref.startsWith("tag: ") && !ref.endsWith("/HEAD")) {
                return ref;
            }
        }
        return "";
    }

    public List<String> getParents() {
        return parents;
    }

    public boolean isMerge() {
        return parents.size() > 1;
    }

    public boolean isRoot() {
        return parents.isEmpty();
    }

    @Override
    public String toString() {
        return shortHash + " " + subject;
    }
}
