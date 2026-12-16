package com.bfr.core.socle;

/**
 * Une ligne de journal (exigence OPS-02) : horodatage monotone, type d'événement,
 * identifiants de session et de commande, message. Jamais de secret dedans.
 */
public final class EntreeJournal {

    private final long instantMs;
    private final String type;
    private final String sessionId;
    private final String commandeId;
    private final String message;

    public EntreeJournal(long instantMs, String type, String sessionId, String commandeId, String message) {
        this.instantMs = instantMs;
        this.type = type;
        this.sessionId = sessionId;
        this.commandeId = commandeId;
        this.message = message;
    }

    public long instantMs() { return instantMs; }
    public String type() { return type; }
    public String sessionId() { return sessionId; }
    public String commandeId() { return commandeId; }
    public String message() { return message; }

    @Override
    public String toString() {
        return String.format("[%8d ms] %-11s session=%s commande=%s %s",
                instantMs, type,
                sessionId == null ? "-" : sessionId,
                commandeId == null ? "-" : commandeId,
                message);
    }
}
