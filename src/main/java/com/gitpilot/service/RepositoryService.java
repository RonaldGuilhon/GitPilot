package com.gitpilot.service;

import com.gitpilot.git.GitService;
import com.gitpilot.model.RepositoryInfo;
import com.gitpilot.repository.RepositoryDao;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de negocio para cadastro e organizacao dos repositórios.
 */
public class RepositoryService {

    private final RepositoryDao dao;
    private final GitService git;

    public RepositoryService(RepositoryDao dao, GitService git) {
        this.dao = dao;
        this.git = git;
    }

    public List<RepositoryInfo> findAll() {
        return dao.findAll();
    }

    public List<RepositoryInfo> findFavorites() {
        return dao.findFavorites();
    }

    public List<RepositoryInfo> findRecent(int limit) {
        return dao.findRecent(limit);
    }

    /** Indica se o diretório informado contem um repositório Git. */
    public boolean isGitRepository(File directory) {
        return git.isRepository(directory);
    }

    /**
     * Cadastra um repositório existente. Lanca IllegalArgumentException se o
     * caminho não for um repositório Git valido.
     */
    public RepositoryInfo add(File directory) {
        File root = git.isRepository(directory) ? git.repositoryRoot(directory) : null;
        if (root == null) {
            throw new IllegalArgumentException(
                    "A pasta selecionada não contem um repositório Git:\n" + directory.getAbsolutePath());
        }
        RepositoryInfo existing = dao.findByPath(root.getAbsolutePath());
        if (existing != null) {
            return existing;
        }
        RepositoryInfo repo = new RepositoryInfo(root.getAbsolutePath());
        repo.setName(root.getName());
        repo.setAddedAt(System.currentTimeMillis());
        repo.setLastOpened(System.currentTimeMillis());
        dao.insert(repo);
        return repo;
    }

    /** Remove o repositório da lista. Nunca remove arquivos do disco. */
    public void remove(RepositoryInfo repo) {
        dao.delete(repo.getId());
    }

    public void setFavorite(RepositoryInfo repo, boolean favorite) {
        repo.setFavorite(favorite);
        dao.setFavorite(repo.getId(), favorite);
    }

    public void touch(RepositoryInfo repo) {
        if (repo == null || repo.getId() <= 0) {
            return;
        }
        repo.setLastOpened(System.currentTimeMillis());
        dao.touch(repo.getId());
    }

    public void rename(RepositoryInfo repo, String name) {
        repo.setName(name);
        dao.updateName(repo.getId(), name);
    }

    /** Verifica se os caminhos cadastrados ainda existem no disco. */
    public List<RepositoryInfo> findMissing() {
        List<RepositoryInfo> missing = new ArrayList<>();
        for (RepositoryInfo r : dao.findAll()) {
            File dir = r.getDirectory();
            if (dir == null || !dir.isDirectory()) {
                missing.add(r);
            }
        }
        return missing;
    }
}
