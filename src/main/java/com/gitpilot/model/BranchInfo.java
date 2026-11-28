package com.gitpilot.model;

/**
 * Branch local ou remota.
 */
public class BranchInfo {

    private String name = "";
    private boolean remote;
    private boolean current;
    private String upstream = "";
    private String lastCommitHash = "";
    private String lastCommitDate = "";
    private String lastCommitSubject = "";
    private int ahead;
    private int behind;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isRemote() {
        return remote;
    }

    public void setRemote(boolean remote) {
        this.remote = remote;
    }

    public boolean isCurrent() {
        return current;
    }

    public void setCurrent(boolean current) {
        this.current = current;
    }

    public String getUpstream() {
        return upstream;
    }

    public void setUpstream(String upstream) {
        this.upstream = upstream;
    }

    public String getLastCommitHash() {
        return lastCommitHash;
    }

    public void setLastCommitHash(String lastCommitHash) {
        this.lastCommitHash = lastCommitHash;
    }

    public String getLastCommitDate() {
        return lastCommitDate;
    }

    public void setLastCommitDate(String lastCommitDate) {
        this.lastCommitDate = lastCommitDate;
    }

    public String getLastCommitSubject() {
        return lastCommitSubject;
    }

    public void setLastCommitSubject(String lastCommitSubject) {
        this.lastCommitSubject = lastCommitSubject;
    }

    public int getAhead() {
        return ahead;
    }

    public void setAhead(int ahead) {
        this.ahead = ahead;
    }

    public int getBehind() {
        return behind;
    }

    public void setBehind(int behind) {
        this.behind = behind;
    }

    public String getTypeLabel() {
        return remote ? "Remota" : "Local";
    }

    @Override
    public String toString() {
        return name;
    }
}
