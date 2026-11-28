package com.gitpilot.model;

/**
 * Tag do repositório.
 */
public class TagInfo {

    private String name = "";
    private String type = "";
    private String targetHash = "";
    private String subject = "";
    private String tagger = "";

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTargetHash() {
        return targetHash;
    }

    public void setTargetHash(String targetHash) {
        this.targetHash = targetHash;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getTagger() {
        return tagger;
    }

    public void setTagger(String tagger) {
        this.tagger = tagger;
    }

    public boolean isAnnotated() {
        return "tag".equals(type);
    }

    @Override
    public String toString() {
        return name;
    }
}
