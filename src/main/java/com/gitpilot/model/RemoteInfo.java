package com.gitpilot.model;

/**
 * Repositorio remoto configurado.
 */
public class RemoteInfo {

    private String name = "";
    private String fetchUrl = "";
    private String pushUrl = "";

    public RemoteInfo() {
    }

    public RemoteInfo(String name, String fetchUrl, String pushUrl) {
        this.name = name;
        this.fetchUrl = fetchUrl;
        this.pushUrl = pushUrl;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFetchUrl() {
        return fetchUrl;
    }

    public void setFetchUrl(String fetchUrl) {
        this.fetchUrl = fetchUrl;
    }

    public String getPushUrl() {
        return pushUrl;
    }

    public void setPushUrl(String pushUrl) {
        this.pushUrl = pushUrl;
    }

    @Override
    public String toString() {
        return name;
    }
}
