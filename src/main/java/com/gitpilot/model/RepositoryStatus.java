package com.gitpilot.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Estado consolidado do repositório (branch atual, sincronização e alterações).
 */
public class RepositoryStatus {

    private String branch = "";
    private boolean detached;
    private String upstream = "";
    private int ahead;
    private int behind;
    private final List<StatusEntry> entries = new ArrayList<>();

    public String getBranch() {
        return branch;
    }

    public void setBranch(String branch) {
        this.branch = branch;
    }

    public boolean isDetached() {
        return detached;
    }

    public void setDetached(boolean detached) {
        this.detached = detached;
    }

    public String getUpstream() {
        return upstream;
    }

    public void setUpstream(String upstream) {
        this.upstream = upstream;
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

    public List<StatusEntry> getEntries() {
        return entries;
    }

    public boolean hasConflicts() {
        for (StatusEntry e : entries) {
            if (e.isConflicted()) {
                return true;
            }
        }
        return false;
    }

    /** Sem alterações pendentes (nem staged, nem unstaged, nem não rastreados). */
    public boolean isClean() {
        return entries.isEmpty();
    }

    /** Há alterações não commitadas (staged, unstaged ou não rastreadas). */
    public boolean hasUncommittedChanges() {
        return !entries.isEmpty();
    }

    public int getStagedCount() {
        int c = 0;
        for (StatusEntry e : entries) {
            if (e.isStaged()) {
                c++;
            }
        }
        return c;
    }
}
