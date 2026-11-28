package com.gitpilot.service;

import com.gitpilot.model.ActivityLogEntry;
import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.repository.ActivityLogDao;

import java.util.List;

/**
 * Registro de auditoria das operacoes Git executadas.
 */
public class ActivityService {

    private final ActivityLogDao dao;

    public ActivityService(ActivityLogDao dao) {
        this.dao = dao;
    }

    public void log(RepositoryInfo repository, String operation, boolean success, String message) {
        ActivityLogEntry entry = new ActivityLogEntry();
        entry.setTimestamp(System.currentTimeMillis());
        entry.setRepositoryName(repository == null ? "" : repository.getName());
        entry.setRepositoryPath(repository == null ? "" : repository.getPath());
        entry.setOperation(operation);
        entry.setSuccess(success);
        entry.setMessage(message == null ? "" : trim(message));
        try {
            dao.insert(entry);
        } catch (RuntimeException ignored) {
            // auditoria nao deve interromper a operacao do usuario
        }
    }

    public List<ActivityLogEntry> recent(int limit) {
        return dao.findRecent(limit);
    }

    private String trim(String message) {
        String value = message.replace("\r", "").trim();
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }
}
