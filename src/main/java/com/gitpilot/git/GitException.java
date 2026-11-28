package com.gitpilot.git;

/**
 * Erro real retornado pela execucao do Git CLI (nunca mascarado).
 */
public class GitException extends RuntimeException {

    private final GitResult result;

    public GitException(String message) {
        super(message);
        this.result = null;
    }

    public GitException(String message, Throwable cause) {
        super(message, cause);
        this.result = null;
    }

    public GitException(String message, GitResult result) {
        super(message);
        this.result = result;
    }

    public GitResult getResult() {
        return result;
    }
}
