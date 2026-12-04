package com.gitpilot.service;

import com.gitpilot.model.RepositoryStatus;
import com.gitpilot.util.UiUtils;

/**
 * Confirmações de segurança antes de operações Git sensíveis.
 *
 * <p>Nunca executa stash/reset automático; apenas avisa e pede confirmação.</p>
 */
public final class GitSafety {

    private GitSafety() {
    }

    /** Verifica se há conflitos ou alterações pendentes antes de trocar de branch. */
    public static boolean confirmCheckout(WorkspaceService workspace, String target) {
        RepositoryStatus status = workspace == null ? null : workspace.getStatus();
        if (status == null) {
            return true;
        }
        if (status.hasConflicts()) {
            UiUtils.warn("Trocar de branch",
                    "Há conflitos de merge não resolvidos.\n"
                            + "Resolva os conflitos ou aborte o merge antes de trocar de branch.");
            return false;
        }
        if (status.hasUncommittedChanges()) {
            StringBuilder message = new StringBuilder(
                    "Há alterações não commitadas na branch atual.\n"
                            + "O Git pode bloquear ou levar alterações para a branch destino.\n\n"
                            + "Recomendado: faça commit ou stash manualmente.\n\n"
                            + "Trocar mesmo assim para '" + (target == null ? "" : target) + "'?\n"
                            + "(nada será descartado ou sobrescrito automaticamente)");
            return UiUtils.confirm("Há alterações não commitadas", message.toString());
        }
        return true;
    }

    /** Verifica conflitos e alterações pendentes antes de merge. */
    public static boolean confirmMerge(WorkspaceService workspace, String source) {
        RepositoryStatus status = workspace == null ? null : workspace.getStatus();
        if (status == null) {
            return true;
        }
        if (status.hasConflicts()) {
            UiUtils.warn("Merge", "Já há conflitos não resolvidos. Aborte ou resolva o merge atual primeiro.");
            return false;
        }
        if (status.hasUncommittedChanges()) {
            return UiUtils.confirm("Merge com alterações pendentes",
                    "Há alterações não commitadas.\n"
                            + "O merge pode falhar ou misturar alterações.\n\n"
                            + "Recomendado: commit ou stash manualmente antes.\n\n"
                            + "Fazer merge de '" + (source == null ? "" : source) + "' mesmo assim?");
        }
        return true;
    }
}
