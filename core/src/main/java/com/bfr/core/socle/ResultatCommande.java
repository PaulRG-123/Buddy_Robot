package com.bfr.core.socle;

/** Résultat d'une commande : statut, date, cause du refus ou de l'échec, et détail éventuel (ex. état lu). */
public final class ResultatCommande {

    private final String commandeId;
    private final StatutCommande statut;
    private final long instantMs;
    private final String cause;
    private final String detail;

    public ResultatCommande(String commandeId, StatutCommande statut, long instantMs, String cause, String detail) {
        this.commandeId = commandeId;
        this.statut = statut;
        this.instantMs = instantMs;
        this.cause = cause;
        this.detail = detail;
    }

    public String commandeId() { return commandeId; }
    public StatutCommande statut() { return statut; }
    public long instantMs() { return instantMs; }
    public String cause() { return cause; }
    public String detail() { return detail; }

    @Override
    public String toString() {
        return statut + (cause == null ? "" : " (" + cause + ")") + (detail == null ? "" : " : " + detail);
    }
}
